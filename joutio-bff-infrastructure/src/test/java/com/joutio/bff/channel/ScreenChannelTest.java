package com.joutio.bff.channel;

import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Les canaux des écrans de partie, reconnus à leur destination et nommés comme la session les tient. */
class ScreenChannelTest {

    @Test
    void the_room_matchmaking_and_game_destinations_are_recognised() {
        assertThat(ScreenChannel.of("/user/queue/rooms/r1"))
                .contains(new ScreenChannel.Room(new RoomIdentifier("r1")));
        assertThat(ScreenChannel.of("/user/queue/matchmakings/k1"))
                .contains(new ScreenChannel.Matchmaking(new MatchmakingIdentifier("k1")));
        assertThat(ScreenChannel.of("/user/queue/games/g1"))
                .contains(new ScreenChannel.Duel(new GameIdentifier("g1")));
    }

    @Test
    void another_destination_is_no_screen_channel() {
        assertThat(ScreenChannel.of("/user/queue/feed")).isEmpty();
        assertThat(ScreenChannel.of("/user/queue/rooms/")).isEmpty();
        assertThat(ScreenChannel.of("/user/queue/games/g1/extra")).isEmpty();
    }

    @Test
    void a_channel_is_sent_to_without_the_user_prefix_and_held_by_the_session_as_is() {
        ScreenChannel.Room room = new ScreenChannel.Room(new RoomIdentifier("r1"));

        assertThat(room.userDestination()).isEqualTo("/queue/rooms/r1");
        assertThat(room.sessionChannel()).isEqualTo(new SessionChannel("/user/queue/rooms/r1"));
    }
}
