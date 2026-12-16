package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.SessionOwnershipPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionReference;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** La maintenance ferme les sessions abandonnées via l'agrégat et publie les mêmes faits et conséquences. */
class SessionMaintenanceServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));

    private final InMemorySessions sessions = new InMemorySessions();
    private final List<DomainEvent> facts = new ArrayList<>();
    private final FakeOwnership ownership = new FakeOwnership();
    private final SessionMaintenanceService service =
            new SessionMaintenanceService(sessions, ownership, facts::add);

    @Test
    void heartbeat_delegates_to_the_ownership_port() {
        service.heartbeat();

        assertThat(ownership.heartbeats).isEqualTo(1);
    }

    @Test
    void closing_abandoned_sessions_closes_them_through_the_aggregate() {
        sessions.update(PLAYER, state -> {
            state.open(S1);
            state.subscribe(S1, ROOM);
            return null;
        });
        ownership.abandoned = List.of(new SessionReference(PLAYER, S1));

        service.closeAbandoned();

        assertThat(facts).containsExactly(new SessionClosed(PLAYER, S1, java.util.Set.of(ROOM)));
        assertThat(sessions.hasSessions(PLAYER)).isFalse();
    }

    @Test
    void closing_previous_incarnation_groups_sessions_by_player() {
        sessions.update(PLAYER, state -> {
            state.open(S1);
            state.open(S2);
            state.subscribe(S1, ROOM);
            return null;
        });
        ownership.previous = List.of(
                new SessionReference(PLAYER, S1),
                new SessionReference(PLAYER, S2));

        service.closePreviousIncarnation();

        assertThat(facts).hasSize(2);
        assertThat(sessions.hasSessions(PLAYER)).isFalse();
    }

    private static final class FakeOwnership implements SessionOwnershipPort {

        private int heartbeats;
        private List<SessionReference> abandoned = List.of();
        private List<SessionReference> previous = List.of();

        @Override
        public void heartbeat() {
            heartbeats++;
        }

        @Override
        public List<SessionReference> abandonedSessions() {
            return abandoned;
        }

        @Override
        public List<SessionReference> previousIncarnationSessions() {
            return previous;
        }
    }

    private static final class InMemorySessions implements Sessions {

        private final Map<PlayerIdentifier, PlayerSessions> stored = new HashMap<>();

        @Override
        public <T> T update(PlayerIdentifier playerId, Function<PlayerSessions, T> change) {
            PlayerSessions current = stored.getOrDefault(playerId, PlayerSessions.empty(playerId));
            T result = change.apply(current);
            stored.put(playerId, current);
            return result;
        }

        @Override
        public boolean isSubscribed(PlayerIdentifier playerId, SessionChannel channel) {
            PlayerSessions current = stored.get(playerId);
            return current != null && current.holds(channel);
        }

        @Override
        public boolean hasSessions(PlayerIdentifier playerId) {
            PlayerSessions current = stored.get(playerId);
            return current != null && current.hasSessions();
        }
    }
}
