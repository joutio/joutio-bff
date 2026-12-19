package com.joutio.bff.room.domain.model;

import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Room reconnaît ses canaux de présence dans les canaux tenus par les sessions, et les nomme. */
class PresenceChannelTest {

    @Test
    void a_room_channel_and_a_matchmaking_channel_are_recognised() {
        assertThat(PresenceChannel.of(new SessionChannel("/topic/rooms/r1/presence")))
                .contains(new RoomChannel(new RoomIdentifier("r1")));
        assertThat(PresenceChannel.of(new SessionChannel("/topic/matchmaking/tickets/k1/presence")))
                .contains(new MatchmakingChannel(new MatchmakingIdentifier("k1")));
    }

    @Test
    void another_presence_channel_is_not_room_s() {
        assertThat(PresenceChannel.of(new SessionChannel("/topic/rooms/r1/extra/presence"))).isEmpty();
        assertThat(PresenceChannel.of(new SessionChannel("/topic/other/presence"))).isEmpty();
    }

    @Test
    void a_channel_is_named_as_the_sessions_hold_it() {
        assertThat(new RoomChannel(new RoomIdentifier("r1")).channel())
                .isEqualTo(new SessionChannel("/topic/rooms/r1/presence"));
        assertThat(new MatchmakingChannel(new MatchmakingIdentifier("k1")).channel())
                .isEqualTo(new SessionChannel("/topic/matchmaking/tickets/k1/presence"));
    }
}
