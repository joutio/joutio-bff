package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.AbandonSessionsCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.CloseSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionDisconnectedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * L'agrégat décide de chaque commande en événements, que seule leur application fait passer dans l'état ; les
 * éléments factuels des événements (sessions restantes, canal déjà tenu ou encore tenu, canaux libérés) sont ceux de
 * l'agrégat au moment de la décision.
 */
class PlayerSessionsTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SubscriptionIdentifier SUB1 = new SubscriptionIdentifier("sub-1");
    private static final SubscriptionIdentifier SUB2 = new SubscriptionIdentifier("sub-2");
    private static final HostIdentifier POD1 = new HostIdentifier("joutio-bff:pod-1");
    private static final HostIdentifier POD2 = new HostIdentifier("joutio-bff:pod-2");
    private static final SessionChannel ROOM = new SessionChannel("/user/queue/rooms/r1");
    private static final SessionChannel MATCHMAKING = new SessionChannel("/user/queue/matchmakings/k1");
    private static final Instant T0 = Instant.parse("2026-12-19T10:00:00Z");
    private static final Instant AFTER_GRACE = T0.plus(SessionRules.DISCONNECT_GRACE);

    private final PlayerSessions sessions = PlayerSessions.empty(PLAYER);

    @Test
    void opening_sessions_counts_the_player_s_sessions() {
        sessions.handle(open(S1, POD1));
        sessions.handle(open(S2, POD2));

        assertThat(sessions.pendingEvents()).containsExactly(
                new SessionOpenedEvent(PLAYER, S1, POD1, T0, 1),
                new SessionOpenedEvent(PLAYER, S2, POD2, T0, 2));
        assertThat(sessions.sessions()).extracting(SessionEntity::getId).containsExactly(S1, S2);
    }

    @Test
    void opening_an_open_session_again_produces_nothing() {
        sessions.handle(open(S1, POD1));
        sessions.handle(open(S1, POD1));

        assertThat(sessions.pendingEvents()).hasSize(1);
    }

    @Test
    void a_subscription_says_whether_the_player_already_held_the_channel() {
        sessions.handle(open(S1, POD1));
        sessions.handle(open(S2, POD1));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(subscribe(S2, SUB1, ROOM));

        assertThat(events(ChannelSubscribedEvent.class)).containsExactly(
                new ChannelSubscribedEvent(PLAYER, S1, SUB1, ROOM, T0, false),
                new ChannelSubscribedEvent(PLAYER, S2, SUB1, ROOM, T0, true));
        assertThat(sessions.holds(ROOM)).isTrue();
    }

    @Test
    void a_known_subscription_an_unknown_session_or_a_disconnected_one_subscribes_nothing() {
        sessions.handle(open(S1, POD1));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(subscribe(S1, SUB1, MATCHMAKING));
        sessions.handle(subscribe(S2, SUB1, ROOM));
        sessions.handle(new DisconnectSessionCommand(PLAYER, S1, T0));
        sessions.handle(subscribe(S1, SUB2, MATCHMAKING));

        assertThat(events(ChannelSubscribedEvent.class)).hasSize(1);
        assertThat(sessions.holds(MATCHMAKING)).isFalse();
    }

    @Test
    void removing_a_subscription_says_whether_the_player_still_holds_the_channel() {
        sessions.handle(open(S1, POD1));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(subscribe(S1, SUB2, ROOM));
        sessions.handle(unsubscribe(S1, SUB1));
        sessions.handle(unsubscribe(S1, SUB2));

        assertThat(events(ChannelUnsubscribedEvent.class)).containsExactly(
                new ChannelUnsubscribedEvent(PLAYER, S1, SUB1, ROOM, T0, true),
                new ChannelUnsubscribedEvent(PLAYER, S1, SUB2, ROOM, T0, false));
        assertThat(sessions.holds(ROOM)).isFalse();
    }

    @Test
    void removing_an_unknown_subscription_produces_nothing() {
        sessions.handle(open(S1, POD1));
        sessions.handle(unsubscribe(S1, SUB1));
        sessions.handle(unsubscribe(S2, SUB1));

        assertThat(events(ChannelUnsubscribedEvent.class)).isEmpty();
    }

    @Test
    void a_disconnected_session_stays_open_until_its_grace_has_elapsed() {
        sessions.handle(open(S1, POD1));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(new DisconnectSessionCommand(PLAYER, S1, T0));
        sessions.handle(new DisconnectSessionCommand(PLAYER, S1, T0.plusSeconds(1)));
        sessions.handle(new CloseSessionCommand(PLAYER, S1, AFTER_GRACE.minusMillis(1)));

        assertThat(events(SessionDisconnectedEvent.class))
                .containsExactly(new SessionDisconnectedEvent(PLAYER, S1, T0));
        assertThat(events(SessionClosedEvent.class)).isEmpty();
        assertThat(sessions.holds(ROOM)).isTrue();

        sessions.handle(new CloseSessionCommand(PLAYER, S1, AFTER_GRACE));

        assertThat(events(SessionClosedEvent.class))
                .containsExactly(new SessionClosedEvent(PLAYER, S1, AFTER_GRACE, 0, Set.of(ROOM)));
        assertThat(sessions.sessions()).isEmpty();
    }

    @Test
    void a_connected_session_is_not_closed() {
        sessions.handle(open(S1, POD1));
        sessions.handle(new CloseSessionCommand(PLAYER, S1, AFTER_GRACE));

        assertThat(events(SessionClosedEvent.class)).isEmpty();
    }

    @Test
    void a_closed_session_releases_only_the_channels_no_other_session_holds() {
        sessions.handle(open(S1, POD1));
        sessions.handle(open(S2, POD1));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(subscribe(S1, SUB2, MATCHMAKING));
        sessions.handle(subscribe(S2, SUB1, ROOM));
        sessions.handle(new DisconnectSessionCommand(PLAYER, S1, T0));
        sessions.handle(new CloseSessionCommand(PLAYER, S1, AFTER_GRACE));

        assertThat(events(SessionClosedEvent.class))
                .containsExactly(new SessionClosedEvent(PLAYER, S1, AFTER_GRACE, 1, Set.of(MATCHMAKING)));
        assertThat(sessions.holds(ROOM)).isTrue();
        assertThat(sessions.holds(MATCHMAKING)).isFalse();
    }

    @Test
    void abandoning_a_host_closes_its_sessions_without_grace() {
        sessions.handle(open(S1, POD1));
        sessions.handle(open(S2, POD2));
        sessions.handle(subscribe(S1, SUB1, ROOM));
        sessions.handle(new AbandonSessionsCommand(PLAYER, POD1, T0));

        assertThat(events(SessionClosedEvent.class))
                .containsExactly(new SessionClosedEvent(PLAYER, S1, T0, 1, Set.of(ROOM)));
        assertThat(sessions.sessions()).extracting(SessionEntity::getId).containsExactly(S2);
    }

    @Test
    void the_aggregate_is_restored_with_its_version_and_without_pending_events() {
        SessionEntity session = SessionEntity.opened(S1, POD1);
        PlayerSessions restored = PlayerSessions.restore(PLAYER, 4, List.of(session));

        assertThat(restored.version()).contains(4L);
        assertThat(restored.pendingEvents()).isEmpty();
        assertThat(PlayerSessions.empty(PLAYER).version()).isEmpty();
    }

    private static OpenSessionCommand open(SessionIdentifier sessionId, HostIdentifier host) {
        return new OpenSessionCommand(PLAYER, sessionId, host, T0);
    }

    private static SubscribeChannelCommand subscribe(SessionIdentifier sessionId,
                                                     SubscriptionIdentifier subscriptionId,
                                                     SessionChannel channel) {
        return new SubscribeChannelCommand(PLAYER, sessionId, subscriptionId, channel, T0);
    }

    private static UnsubscribeChannelCommand unsubscribe(SessionIdentifier sessionId,
                                                         SubscriptionIdentifier subscriptionId) {
        return new UnsubscribeChannelCommand(PLAYER, sessionId, subscriptionId, T0);
    }

    private <E extends PlayerSessionsEvent> List<E> events(Class<E> type) {
        return sessions.pendingEvents().stream().filter(type::isInstance).map(type::cast).toList();
    }
}
