package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.application.port.out.PlayerPresencePort;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.ChannelSubscription;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Le joueur est en ligne tant qu'il a une session ; ses canaux partent en événements, premier et dernier compris. */
class SessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SubscriptionIdentifier SUB_1 = new SubscriptionIdentifier("sub-1");
    private static final SubscriptionIdentifier SUB_2 = new SubscriptionIdentifier("sub-2");
    private static final PresenceChannel ROOM = new PresenceChannel("/topic/rooms/r1/presence");
    private static final SessionInstance POD = SessionInstance.of("joutio-bff", "pod-1");
    private static final SessionInstance DEAD_POD = SessionInstance.of("joutio-bff", "pod-2");

    private final InMemorySessions sessions = new InMemorySessions();
    private final List<DomainEvent> events = new ArrayList<>();
    private final PlayerPresencePort players = mock(PlayerPresencePort.class);
    private final SessionService service =
            new SessionService(sessions, events::add, players, POD, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void every_session_puts_the_player_online() {
        service.open(S1, PLAYER);
        service.open(S2, PLAYER);

        verify(players, times(2)).markOnline(PLAYER, NOW);
    }

    @Test
    void only_the_last_session_puts_the_player_offline() {
        service.open(S1, PLAYER);
        service.open(S2, PLAYER);

        service.close(S1);
        verify(players, never()).markOffline(any(), any());

        service.close(S2);
        verify(players).markOffline(PLAYER, NOW);
    }

    @Test
    void the_player_is_subscribed_while_one_of_his_sessions_holds_the_channel() {
        service.open(S1, PLAYER);
        service.subscribe(S1, SUB_1, ROOM);
        assertThat(service.isSubscribed(PLAYER, ROOM)).isTrue();

        service.unsubscribe(S1, SUB_1);
        assertThat(service.isSubscribed(PLAYER, ROOM)).isFalse();
    }

    @Test
    void the_first_subscription_of_the_player_to_a_channel_is_first() {
        service.open(S1, PLAYER);
        service.open(S2, PLAYER);

        service.subscribe(S1, SUB_1, ROOM);
        service.subscribe(S2, SUB_1, ROOM);

        assertThat(events).containsExactly(
                new ChannelSubscribed(PLAYER, ROOM, true),
                new ChannelSubscribed(PLAYER, ROOM, false));
    }

    @Test
    void the_last_unsubscription_of_the_player_from_a_channel_is_last() {
        service.open(S1, PLAYER);
        service.open(S2, PLAYER);
        service.subscribe(S1, SUB_1, ROOM);
        service.subscribe(S2, SUB_1, ROOM);
        events.clear();

        service.unsubscribe(S1, SUB_1);
        service.unsubscribe(S2, SUB_1);

        assertThat(events).containsExactly(
                new ChannelUnsubscribed(PLAYER, ROOM, false),
                new ChannelUnsubscribed(PLAYER, ROOM, true));
    }

    @Test
    void unsubscribing_from_another_destination_publishes_nothing() {
        service.open(S1, PLAYER);

        service.unsubscribe(S1, SUB_2);

        assertThat(events).isEmpty();
    }

    @Test
    void a_closed_session_leaves_only_the_channels_no_other_session_holds() {
        PresenceChannel ticket = new PresenceChannel("/topic/matchmaking/tickets/k1/presence");
        service.open(S1, PLAYER);
        service.open(S2, PLAYER);
        service.subscribe(S1, SUB_1, ROOM);
        service.subscribe(S1, SUB_2, ticket);
        service.subscribe(S2, SUB_1, ROOM);
        events.clear();

        service.close(S1);

        assertThat(events).containsExactly(new SessionClosed(PLAYER, List.of(ticket)));
    }

    @Test
    void the_sessions_of_a_dead_pod_are_closed() {
        Session stale = Session.restore(S2, PLAYER, DEAD_POD, NOW.minusSeconds(120), List.of(
                new ChannelSubscription(SUB_1, ROOM)));
        sessions.save(stale);

        service.closeStale();

        assertThat(sessions.findById(S2)).isEmpty();
        assertThat(events).containsExactly(new SessionClosed(PLAYER, List.of(ROOM)));
        verify(players).markOffline(PLAYER, NOW);
    }

    @Test
    void a_recently_renewed_session_stays_open() {
        sessions.save(Session.restore(S2, PLAYER, DEAD_POD, NOW.minusSeconds(60), List.of()));

        service.closeStale();

        assertThat(sessions.findById(S2)).isPresent();
    }

    @Test
    void the_pod_closes_only_its_own_sessions() {
        service.open(S1, PLAYER);
        sessions.save(Session.open(S2, PLAYER, DEAD_POD, NOW));

        service.closePodSessions();

        assertThat(sessions.findById(S1)).isEmpty();
        assertThat(sessions.findById(S2)).isPresent();
        verify(players, never()).markOffline(any(), any());
    }

    /** Les sessions enregistrées, relues comme par la persistance (copie à chaque lecture). */
    private static final class InMemorySessions implements Sessions {

        private final Map<SessionIdentifier, Session> stored = new LinkedHashMap<>();

        @Override
        public Optional<Session> findById(SessionIdentifier id) {
            return Optional.ofNullable(stored.get(id)).map(InMemorySessions::copy);
        }

        @Override
        public void save(Session session) {
            stored.put(session.getId(), copy(session));
        }

        @Override
        public void delete(Session session) {
            stored.remove(session.getId());
        }

        @Override
        public List<Session> findStale(Instant before) {
            return stored.values().stream()
                    .filter(session -> session.renewedAt().isBefore(before))
                    .map(InMemorySessions::copy)
                    .toList();
        }

        @Override
        public List<Session> findByPod(SessionInstance pod) {
            return stored.values().stream()
                    .filter(session -> session.pod().equals(pod))
                    .map(InMemorySessions::copy)
                    .toList();
        }

        @Override
        public void renew(SessionInstance pod, Instant at) {
            for (Session session : findByPod(pod)) {
                save(Session.restore(session.getId(), session.playerId(), pod, at, session.subscriptions()));
            }
        }

        @Override
        public int countByPlayer(PlayerIdentifier playerId) {
            return (int) stored.values().stream()
                    .filter(session -> session.playerId().equals(playerId))
                    .count();
        }

        @Override
        public int countByPlayerAndChannel(PlayerIdentifier playerId, PresenceChannel channel) {
            return (int) stored.values().stream()
                    .filter(session -> session.playerId().equals(playerId))
                    .flatMap(session -> session.subscriptions().stream())
                    .filter(subscription -> subscription.channel().equals(channel))
                    .count();
        }

        private static Session copy(Session session) {
            return Session.restore(
                    session.getId(),
                    session.playerId(),
                    session.pod(),
                    session.renewedAt(),
                    session.subscriptions());
        }
    }
}
