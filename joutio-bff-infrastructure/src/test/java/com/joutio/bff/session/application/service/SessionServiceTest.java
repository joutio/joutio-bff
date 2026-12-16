package com.joutio.bff.session.application.service;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSession;
import com.joutio.bff.session.domain.model.PlayerSessionsChange;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.bff.session.domain.port.out.PlayerPresencePort;
import com.joutio.bff.session.domain.port.out.PlayerSessionsRepositoryPort;
import com.joutio.bff.session.domain.port.out.RoomPresencePort;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le service applique l'agrégat dans la mise à jour du stockage et émet ses signaux chez player et matchmaking. */
class SessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionInstance POD = SessionInstance.of("joutio-bff", "pod-1");

    private final InMemoryStore store = new InMemoryStore();
    private final PlayerPresencePort players = mock(PlayerPresencePort.class);
    private final RoomPresencePort rooms = mock(RoomPresencePort.class);
    private final SessionService sessions =
            new SessionService(store, players, rooms, POD, Clock.fixed(NOW, ZoneOffset.UTC));

    SessionServiceTest() {
        when(rooms.enter(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(rooms.leave(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void the_instance_is_the_application_and_the_host() {
        assertThat(sessions.instance()).isEqualTo(new SessionInstance("joutio-bff:pod-1"));
    }

    @Test
    void only_the_first_session_puts_the_player_online() {
        sessions.open(S1, PLAYER);
        sessions.open(S2, PLAYER);

        verify(players, times(1)).markOnline(PLAYER, NOW);
    }

    @Test
    void only_the_last_session_puts_the_player_offline() {
        sessions.open(S1, PLAYER);
        sessions.open(S2, PLAYER);

        sessions.close(S1);
        verify(players, never()).markOffline(any(), any());

        sessions.close(S2);
        verify(players, times(1)).markOffline(PLAYER, NOW);
    }

    @Test
    void a_room_is_entered_once_and_left_with_its_last_session() {
        sessions.enterRoom(S1, PLAYER, ROOM).join();
        sessions.enterRoom(S2, PLAYER, ROOM).join();
        verify(rooms, times(1)).enter(ROOM, PLAYER);

        sessions.leaveRoom(S1, PLAYER, ROOM);
        verify(rooms, never()).leave(any(), any(), any());

        sessions.leaveRoom(S2, PLAYER, ROOM);
        verify(rooms).leave(ROOM, PLAYER, RoomLeaveReason.LEFT);
    }

    @Test
    void a_disconnection_leaves_the_rooms_of_the_session_as_offline() {
        sessions.open(S1, PLAYER);
        sessions.enterRoom(S1, PLAYER, ROOM).join();

        sessions.close(S1);

        verify(rooms).leave(ROOM, PLAYER, RoomLeaveReason.OFFLINE);
        verify(players).markOffline(PLAYER, NOW);
    }

    @Test
    void a_refused_entry_no_longer_counts_and_sends_no_leave() {
        sessions.enterRoom(S1, PLAYER, ROOM).join();

        sessions.abandonRoom(S1, PLAYER, ROOM);
        sessions.close(S1);

        verify(rooms, never()).leave(any(), any(), any());
    }

    @Test
    void a_leave_refused_by_matchmaking_is_ignored() {
        when(rooms.leave(any(), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("room purged")));
        sessions.enterRoom(S1, PLAYER, ROOM).join();

        sessions.leaveRoom(S1, PLAYER, ROOM);

        assertThat(store.sessionsOf(PLAYER)).isEmpty();
    }

    @Test
    void the_sweep_closes_the_sessions_of_a_dead_pod() {
        PlayerIdentifier other = new PlayerIdentifier("u9");
        Instant stale = NOW.minus(SessionRules.SESSION_TTL).minusSeconds(1);
        PlayerSession dead = new PlayerSession(new SessionIdentifier("s9"), null, new SessionInstance("joutio-bff:dead"), stale);
        store.put(other, dead);

        sessions.sweep();

        verify(players).markOffline(other, NOW);
        assertThat(store.sessionsOf(other)).isEmpty();
    }

    @Test
    void the_instance_closes_its_sessions_at_shutdown() {
        sessions.open(S1, PLAYER);

        sessions.closeInstance();

        verify(players).markOffline(PLAYER, NOW);
    }

    /** Le stockage partagé, en mémoire : la mise à jour d'un joueur est atomique. */
    static final class InMemoryStore implements PlayerSessionsRepositoryPort {

        private final Map<PlayerIdentifier, List<PlayerSession>> rows = new HashMap<>();

        synchronized void put(PlayerIdentifier playerId, PlayerSession session) {
            rows.computeIfAbsent(playerId, _ -> new ArrayList<>()).add(session);
        }

        synchronized List<PlayerSession> sessionsOf(PlayerIdentifier playerId) {
            return List.copyOf(rows.getOrDefault(playerId, List.of()));
        }

        @Override
        public synchronized List<PresenceSignal> update(
                PlayerIdentifier playerId,
                Function<PlayerSessionsSnapshot, PlayerSessionsChange> change) {
            PlayerSessionsSnapshot current = new PlayerSessionsSnapshot(playerId, sessionsOf(playerId));
            PlayerSessionsChange applied = change.apply(current);
            rows.put(playerId, new ArrayList<>(applied.sessions().sessions()));
            return applied.signals();
        }

        @Override
        public synchronized List<PlayerIdentifier> playersOf(SessionIdentifier sessionId) {
            return playersWith(session -> session.sessionId().equals(sessionId));
        }

        @Override
        public synchronized void renew(SessionInstance instance, Instant at) {
            rows.values().forEach(sessions -> sessions.replaceAll(session -> {
                if (!session.instance().equals(instance)) {
                    return session;
                }
                return new PlayerSession(session.sessionId(), session.roomId(), instance, at);
            }));
        }

        @Override
        public synchronized List<PlayerIdentifier> staleSince(Instant before) {
            return playersWith(session -> session.renewedBefore(before));
        }

        @Override
        public synchronized List<PlayerIdentifier> leftBy(SessionInstance instance, Instant before) {
            return playersWith(session -> session.instance().equals(instance) && session.renewedBefore(before));
        }

        private List<PlayerIdentifier> playersWith(Predicate<PlayerSession> matching) {
            return rows.entrySet().stream()
                    .filter(entry -> entry.getValue().stream().anyMatch(matching))
                    .map(Map.Entry::getKey)
                    .toList();
        }
    }
}
