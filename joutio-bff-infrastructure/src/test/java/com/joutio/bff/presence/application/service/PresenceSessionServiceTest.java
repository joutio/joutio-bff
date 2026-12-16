package com.joutio.bff.presence.application.service;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.model.PresenceInstance;
import com.joutio.bff.presence.domain.model.PresenceRules;
import com.joutio.bff.presence.domain.model.PresenceScope;
import com.joutio.bff.presence.domain.model.PresenceSession;
import com.joutio.bff.presence.domain.port.out.PlayerPresencePort;
import com.joutio.bff.presence.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.bff.room.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.room.domain.port.in.LeaveRoomUseCase;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La première session d'une portée met en ligne ou fait entrer, la dernière met hors ligne ou fait sortir. */
class PresenceSessionServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final com.joutio.matchmaking.domain.identifier.PlayerIdentifier ROOM_PLAYER =
            new com.joutio.matchmaking.domain.identifier.PlayerIdentifier("u1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PresenceSessionIdentifier S1 = new PresenceSessionIdentifier("s1");
    private static final PresenceSessionIdentifier S2 = new PresenceSessionIdentifier("s2");

    private final InMemoryStore store = new InMemoryStore();
    private final PlayerPresencePort players = mock(PlayerPresencePort.class);
    private final EnterRoomUseCase enterRoom = mock(EnterRoomUseCase.class);
    private final LeaveRoomUseCase leaveRoom = mock(LeaveRoomUseCase.class);
    private final PresenceSessionService sessions =
            new PresenceSessionService(store,
                    players,
                    enterRoom,
                    leaveRoom,
                    PresenceInstance.of("joutio-bff", "pod-1"));

    PresenceSessionServiceTest() {
        when(enterRoom.enter(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(leaveRoom.leave(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void the_instance_is_the_application_and_the_host() {
        assertThat(sessions.instance()).isEqualTo(new PresenceInstance("joutio-bff:pod-1"));
    }

    @Test
    void only_the_first_session_puts_the_player_online() {
        sessions.open(S1, PLAYER);
        sessions.open(S2, PLAYER);

        verify(players, times(1)).markOnline(any(), any());
    }

    @Test
    void only_the_last_session_puts_the_player_offline() {
        sessions.open(S1, PLAYER);
        sessions.open(S2, PLAYER);

        sessions.close(S1);
        verify(players, never()).markOffline(any(), any());

        sessions.close(S2);
        verify(players, times(1)).markOffline(any(), any());
    }

    @Test
    void a_room_is_entered_once_and_left_with_its_last_session() {
        sessions.enterRoom(S1, PLAYER, ROOM).join();
        sessions.enterRoom(S2, PLAYER, ROOM).join();
        verify(enterRoom, times(1)).enter(ROOM, ROOM_PLAYER);

        sessions.leaveRoom(S1, PLAYER, ROOM);
        verify(leaveRoom, never()).leave(any(), any(), any());

        sessions.leaveRoom(S2, PLAYER, ROOM);
        verify(leaveRoom).leave(ROOM, ROOM_PLAYER, RoomLeaveReason.LEFT);
    }

    @Test
    void a_disconnection_leaves_the_rooms_of_the_session_as_offline() {
        sessions.open(S1, PLAYER);
        sessions.enterRoom(S1, PLAYER, ROOM).join();

        sessions.close(S1);

        verify(leaveRoom).leave(ROOM, ROOM_PLAYER, RoomLeaveReason.OFFLINE);
        verify(players).markOffline(any(), any());
    }

    @Test
    void a_refused_entry_no_longer_counts_and_sends_no_leave() {
        sessions.enterRoom(S1, PLAYER, ROOM).join();

        sessions.abandonRoom(S1, PLAYER, ROOM);
        sessions.close(S1);

        verify(leaveRoom, never()).leave(any(), any(), any());
    }

    @Test
    void the_sweep_closes_the_sessions_of_a_dead_pod() {
        PresenceSession dead = new PresenceSession(new PresenceSessionIdentifier("s9"),
                PresenceScope.connection(new PlayerIdentifier("u9")));
        store.open(dead,
                new PresenceInstance("joutio-bff:dead"),
                Instant.now().minus(PresenceRules.SESSION_TTL).minusSeconds(1));

        sessions.sweep();

        verify(players).markOffline(any(), any());
    }

    @Test
    void the_instance_closes_its_sessions_at_shutdown() {
        sessions.open(S1, PLAYER);

        sessions.closeInstance();

        verify(players).markOffline(any(), any());
    }

    /** Le store partagé, en mémoire. */
    static final class InMemoryStore implements PresenceSessionRepositoryPort {

        private record Row(PresenceSession session, PresenceInstance instance, Instant renewedAt) {
        }

        private final List<Row> rows = new ArrayList<>();

        @Override
        public synchronized boolean open(PresenceSession session, PresenceInstance instance, Instant at) {
            boolean first = rows.stream().noneMatch(row -> row.session().scope().equals(session.scope()));
            boolean exists = rows.stream().anyMatch(row -> row.session().equals(session));
            if (exists) {
                return false;
            }
            rows.add(new Row(session, instance, at));
            return first;
        }

        @Override
        public synchronized boolean close(PresenceSession session) {
            boolean removed = rows.removeIf(row -> row.session().equals(session));
            boolean last = rows.stream().noneMatch(row -> row.session().scope().equals(session.scope()));
            return removed && last;
        }

        @Override
        public synchronized List<PresenceSession> sessionsOf(PresenceSessionIdentifier sessionId) {
            return rows.stream()
                    .map(Row::session)
                    .filter(session -> session.sessionId().equals(sessionId))
                    .toList();
        }

        @Override
        public synchronized void renew(PresenceInstance instance, Instant at) {
            rows.replaceAll(row -> {
                if (row.instance().equals(instance)) {
                    return new Row(row.session(), instance, at);
                }
                return row;
            });
        }

        @Override
        public synchronized List<PresenceSession> staleSince(Instant before) {
            return rows.stream().filter(row -> row.renewedAt().isBefore(before)).map(Row::session).toList();
        }

        @Override
        public synchronized List<PresenceSession> leftBy(PresenceInstance instance, Instant before) {
            return rows.stream()
                    .filter(row -> row.instance().equals(instance))
                    .filter(row -> row.renewedAt().isBefore(before))
                    .map(Row::session)
                    .toList();
        }
    }
}
