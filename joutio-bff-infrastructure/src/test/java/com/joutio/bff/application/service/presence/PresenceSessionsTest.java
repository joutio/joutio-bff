package com.joutio.bff.application.service.presence;

import com.joutio.bff.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.bff.application.service.game.RoomService;

import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La première session d'une portée met en ligne ou fait entrer, la dernière met hors ligne ou fait sortir. */
class PresenceSessionsTest {

    private final InMemoryStore store = new InMemoryStore();
    private final RoomService rooms = mock(RoomService.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final PresenceSessions sessions = new PresenceSessions(store, rooms, commandGateway, "joutio-bff", "pod-1");

    PresenceSessionsTest() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(rooms.enter(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(rooms.leave(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void only_the_first_session_puts_the_player_online() {
        sessions.connect("s1", "u1");
        sessions.connect("s2", "u1");

        verify(commandGateway, times(1)).send(isA(MarkPlayerOnlineCommand.class));
    }

    @Test
    void only_the_last_session_puts_the_player_offline() {
        sessions.connect("s1", "u1");
        sessions.connect("s2", "u1");

        sessions.disconnect("s1");
        verify(commandGateway, never()).send(isA(MarkPlayerOfflineCommand.class));

        sessions.disconnect("s2");
        verify(commandGateway, times(1)).send(isA(MarkPlayerOfflineCommand.class));
    }

    @Test
    void a_room_is_entered_once_and_left_with_its_last_session() {
        sessions.enterRoom("s1", "u1", "room-1").join();
        sessions.enterRoom("s2", "u1", "room-1").join();
        verify(rooms, times(1)).enter("room-1", "u1");

        sessions.leaveRoom("s1", "u1", "room-1");
        verify(rooms, never()).leave(any(), any(), any());

        sessions.leaveRoom("s2", "u1", "room-1");
        verify(rooms).leave("room-1", "u1", RoomLeaveReason.LEFT);
    }

    @Test
    void a_disconnection_leaves_the_rooms_of_the_session_as_offline() {
        sessions.connect("s1", "u1");
        sessions.enterRoom("s1", "u1", "room-1").join();

        sessions.disconnect("s1");

        verify(rooms).leave("room-1", "u1", RoomLeaveReason.OFFLINE);
        verify(commandGateway).send(isA(MarkPlayerOfflineCommand.class));
    }

    @Test
    void a_refused_entry_no_longer_counts_and_sends_no_leave() {
        sessions.enterRoom("s1", "u1", "room-1").join();

        sessions.abandonRoom("s1", "u1", "room-1");
        sessions.disconnect("s1");

        verify(rooms, never()).leave(any(), any(), any());
    }

    @Test
    void the_sweep_closes_the_sessions_of_a_dead_pod() {
        store.open(new PresenceSessionRepositoryPort.Session("s9", new PresenceSessionRepositoryPort.Scope("u9", null)),
                "joutio-bff:dead", Instant.now().minus(PresenceSessions.SESSION_TTL).minusSeconds(1));

        sessions.sweep();

        verify(commandGateway).send(isA(MarkPlayerOfflineCommand.class));
    }

    /** Le store partagé, en mémoire. */
    static final class InMemoryStore implements PresenceSessionRepositoryPort {

        private record Row(Session session, String instanceId, Instant renewedAt) {
        }

        private final List<Row> rows = new ArrayList<>();

        @Override
        public synchronized boolean open(Session session, String instanceId, Instant at) {
            boolean first = rows.stream().noneMatch(row -> row.session().scope().equals(session.scope()));
            boolean exists = rows.stream().anyMatch(row -> row.session().equals(session));
            if (exists) {
                return false;
            }
            rows.add(new Row(session, instanceId, at));
            return first;
        }

        @Override
        public synchronized boolean close(Session session) {
            boolean removed = rows.removeIf(row -> row.session().equals(session));
            boolean last = rows.stream().noneMatch(row -> row.session().scope().equals(session.scope()));
            return removed && last;
        }

        @Override
        public synchronized List<Session> sessionsOf(String sessionId) {
            return rows.stream()
                    .map(Row::session)
                    .filter(session -> Objects.equals(session.sessionId(), sessionId))
                    .toList();
        }

        @Override
        public synchronized void renew(String instanceId, Instant at) {
            rows.replaceAll(row -> {
                if (row.instanceId().equals(instanceId)) {
                    return new Row(row.session(), instanceId, at);
                }
                return row;
            });
        }

        @Override
        public synchronized List<Session> staleSince(Instant before) {
            return rows.stream().filter(row -> row.renewedAt().isBefore(before)).map(Row::session).toList();
        }

        @Override
        public synchronized List<Session> leftBy(String instanceId, Instant before) {
            return rows.stream()
                    .filter(row -> row.instanceId().equals(instanceId))
                    .filter(row -> row.renewedAt().isBefore(before))
                    .map(Row::session)
                    .toList();
        }
    }
}
