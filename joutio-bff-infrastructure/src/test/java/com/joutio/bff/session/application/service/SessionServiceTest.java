package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.application.port.out.HostLeasePort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.command.AbandonExpiredHostsCommand;
import com.joutio.bff.session.domain.command.AbandonHostCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.command.RenewHostLeaseCommand;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Chaque commande charge l'agrégat du joueur, le fait décider, l'enregistre puis publie ses événements ; la
 * maintenance ferme, joueur par joueur, les sessions d'une instance qui ne les porte plus.
 */
class SessionServiceTest {

    private static final PlayerIdentifier U1 = new PlayerIdentifier("u1");
    private static final PlayerIdentifier U2 = new PlayerIdentifier("u2");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SubscriptionIdentifier SUB = new SubscriptionIdentifier("sub-1");
    private static final HostIdentifier POD1 = new HostIdentifier("joutio-bff:pod-1");
    private static final HostIdentifier POD2 = new HostIdentifier("joutio-bff:pod-2");
    private static final SessionChannel ROOM = new SessionChannel("/topic/rooms/r1/presence");
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

    private final InMemorySessions sessions = new InMemorySessions();
    private final HostLeasePort leases = mock(HostLeasePort.class);
    private final List<PlayerSessionsEvent> published = new ArrayList<>();
    private final SessionService service = new SessionService(sessions, leases, published::add);

    @Test
    void a_command_is_saved_then_its_events_are_published_and_the_player_returned() {
        PlayerIdentifier player = service.open(new OpenSessionCommand(U1, S1, POD1, NOW));
        service.subscribe(new SubscribeChannelCommand(U1, S1, SUB, ROOM, NOW));

        assertThat(player).isEqualTo(U1);
        assertThat(published).containsExactly(
                new SessionOpenedEvent(U1, S1, POD1, NOW, 1),
                new ChannelSubscribedEvent(U1, S1, SUB, ROOM, NOW, false));
        assertThat(sessions.saves).isEqualTo(2);
        assertThat(service.isSubscribed(new CheckChannelSubscriptionQuery(U1, ROOM))).isTrue();
    }

    @Test
    void a_command_without_effect_saves_and_publishes_nothing() {
        service.unsubscribe(new UnsubscribeChannelCommand(U1, S1, SUB, NOW));

        assertThat(sessions.saves).isZero();
        assertThat(published).isEmpty();
        assertThat(service.isSubscribed(new CheckChannelSubscriptionQuery(U1, ROOM))).isFalse();
    }

    @Test
    void a_version_conflict_replays_the_command_from_a_fresh_load() {
        service.open(new OpenSessionCommand(U1, S1, POD1, NOW));
        published.clear();
        sessions.conflicts = 1;

        service.open(new OpenSessionCommand(U1, S2, POD1, NOW));

        assertThat(sessions.saves).isEqualTo(2);
        assertThat(published).containsExactly(new SessionOpenedEvent(U1, S2, POD1, NOW, 2));
    }

    @Test
    void renewing_the_lease_renews_the_host_s() {
        service.renew(new RenewHostLeaseCommand(POD1, NOW));

        verify(leases).renew(POD1, NOW);
    }

    @Test
    void abandoning_a_host_closes_the_sessions_it_hosts_player_by_player() {
        service.open(new OpenSessionCommand(U1, S1, POD1, NOW));
        service.open(new OpenSessionCommand(U2, S2, POD2, NOW));
        published.clear();

        service.abandon(new AbandonHostCommand(POD1, NOW));

        assertThat(published).containsExactly(new SessionClosedEvent(U1, S1, NOW, 0, Set.of()));
    }

    @Test
    void the_sessions_of_expired_hosts_are_closed() {
        service.open(new OpenSessionCommand(U1, S1, POD2, NOW));
        service.disconnect(new DisconnectSessionCommand(U1, S1, NOW));
        published.clear();
        when(leases.expiredHosts(NOW)).thenReturn(List.of(POD2));

        service.abandonExpired(new AbandonExpiredHostsCommand(NOW));

        assertThat(published).containsExactly(new SessionClosedEvent(U1, S1, NOW, 0, Set.of()));
    }

    /** Un dépôt en mémoire qui relit un agrégat neuf à chaque chargement et contrôle la version comme JPA. */
    private static final class InMemorySessions implements Sessions {

        private final Map<PlayerIdentifier, Stored> stored = new HashMap<>();
        private int saves;
        private int conflicts;

        @Override
        public Optional<PlayerSessions> findById(PlayerIdentifier playerId) {
            return Optional.ofNullable(stored.get(playerId))
                    .map(row -> PlayerSessions.restore(playerId, row.version(), copies(row.sessions())));
        }

        @Override
        public void save(PlayerSessions aggregate) {
            if (conflicts > 0) {
                conflicts--;
                throw BffError.AGGREGATE_VERSION_CONFLICT.problem();
            }
            long next = aggregate.version().map(version -> version + 1).orElse(0L);
            stored.put(aggregate.getId(), new Stored(next, copies(aggregate.sessions())));
            saves++;
        }

        @Override
        public List<PlayerIdentifier> findPlayersHostedBy(HostIdentifier host) {
            return stored.entrySet().stream()
                    .filter(entry -> entry.getValue().sessions().stream()
                            .anyMatch(session -> session.host().equals(host)))
                    .map(Map.Entry::getKey)
                    .toList();
        }

        private static List<SessionEntity> copies(List<SessionEntity> sessions) {
            return sessions.stream()
                    .map(session -> new SessionEntity(session.getId(), session.host(), session.subscriptions(),
                            session.disconnectedAt().orElse(null)))
                    .toList();
        }

        private record Stored(long version, List<SessionEntity> sessions) {
        }
    }
}
