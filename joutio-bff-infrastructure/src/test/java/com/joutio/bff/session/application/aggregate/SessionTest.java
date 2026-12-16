package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.ChannelSubscription;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Une session ouvre et ferme des canaux de présence, chacun sous son abonnement. */
class SessionTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PresenceChannel ROOM = new PresenceChannel("/topic/rooms/r1/presence");
    private static final PresenceChannel TICKET = new PresenceChannel("/topic/matchmaking/tickets/k1/presence");
    private static final SubscriptionIdentifier SUB_1 = new SubscriptionIdentifier("sub-1");
    private static final SubscriptionIdentifier SUB_2 = new SubscriptionIdentifier("sub-2");

    @Test
    void a_session_opens_without_channel() {
        Session session = open();

        assertThat(session.getId()).isEqualTo(new SessionIdentifier("s1"));
        assertThat(session.playerId()).isEqualTo(new PlayerIdentifier("u1"));
        assertThat(session.pod()).isEqualTo(new SessionInstance("joutio-bff:pod-1"));
        assertThat(session.renewedAt()).isEqualTo(NOW);
        assertThat(session.channels()).isEmpty();
    }

    @Test
    void unsubscribing_gives_back_the_channel_of_the_subscription() {
        Session session = open();
        session.subscribe(SUB_1, ROOM);
        session.subscribe(SUB_2, TICKET);

        assertThat(session.unsubscribe(SUB_1)).contains(ROOM);
        assertThat(session.subscriptions()).containsExactly(new ChannelSubscription(SUB_2, TICKET));
    }

    @Test
    void another_subscription_is_not_a_presence_channel() {
        Session session = open();

        assertThat(session.unsubscribe(SUB_1)).isEmpty();
    }

    @Test
    void a_channel_open_twice_is_listed_once() {
        Session session = open();
        session.subscribe(SUB_1, ROOM);
        session.subscribe(SUB_2, ROOM);

        assertThat(session.channels()).containsExactly(ROOM);
    }

    private static Session open() {
        return Session.open(
                new SessionIdentifier("s1"),
                new PlayerIdentifier("u1"),
                new SessionInstance("joutio-bff:pod-1"),
                NOW);
    }
}
