package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Le codec STOMP et le comptage des abonnements par session restent des détails d'adaptateur. */
class SessionStompListenerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));
    private static final SessionChannel TICKET = new MatchmakingChannel(new MatchmakingIdentifier("k1"));

    private final SessionStompListener.SessionChannelCodec codec =
            new SessionStompListener.SessionChannelCodec();
    private final SessionStompListener.SessionChannelSubscriptions subscriptions =
            new SessionStompListener.SessionChannelSubscriptions();

    @Test
    void the_codec_decodes_the_two_known_stomp_destinations() {
        assertThat(codec.decode("/topic/rooms/r1/presence")).contains(ROOM);
        assertThat(codec.decode("/topic/matchmaking/tickets/k1/presence")).contains(TICKET);
        assertThat(codec.decode("/topic/queries/topic/t1")).isEmpty();
        assertThat(codec.decode("/topic/rooms/r1/presence/extra")).isEmpty();
        assertThat(codec.decode(null)).isEmpty();
    }

    @Test
    void only_the_first_stomp_subscription_to_a_channel_opens_it_in_the_domain() {
        subscriptions.connected("s1", PLAYER);

        assertThat(subscriptions.subscribe("s1", "sub-1", ROOM)).isTrue();
        assertThat(subscriptions.subscribe("s1", "sub-2", ROOM)).isFalse();
        assertThat(subscriptions.unsubscribe("s1", "sub-1")).isEmpty();
        assertThat(subscriptions.unsubscribe("s1", "sub-2")).contains(ROOM);
    }

    @Test
    void a_session_can_open_several_channels_and_disconnect_returns_its_player() {
        subscriptions.connected("s1", PLAYER);

        assertThat(subscriptions.subscribe("s1", "sub-1", ROOM)).isTrue();
        assertThat(subscriptions.subscribe("s1", "sub-2", TICKET)).isTrue();
        assertThat(subscriptions.playerOf("s1")).contains(PLAYER);
        assertThat(subscriptions.disconnected("s1")).contains(PLAYER);
        assertThat(subscriptions.playerOf("s1")).isEmpty();
        assertThat(subscriptions.subscribe("s1", "sub-3", ROOM)).isFalse();
    }

    @Test
    void unknown_subscriptions_are_ignored() {
        assertThat(subscriptions.subscribe("unknown", "sub-1", ROOM)).isFalse();
        assertThat(subscriptions.unsubscribe("unknown", "sub-1")).isEqualTo(Optional.empty());
        assertThat(subscriptions.playerOf("unknown")).isEmpty();
    }
}
