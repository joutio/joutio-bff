package com.joutio.bff.screen.shared;

import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static org.assertj.core.api.Assertions.assertThat;

/** Les salons du joueur qui attendent leurs joueurs, rangés comme les écrans les montrent. */
class PlayerRoomsTest {

    private final Room challengeRoom = room("r1", RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS, "t1", "ada", "me");
    private final Room rematchRoom = room("r2", RoomOrigin.REMATCH, RoomStatus.WAITING_PLAYERS, "t2", "me", "bob");
    private final Room launched = room("r3", RoomOrigin.CHALLENGE, RoomStatus.GAME_CREATED, "t1", "ada", "me");
    private final Room shared = room("r4", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t4", "me");
    private final Room bot = room("r5", RoomOrigin.BOT, RoomStatus.WAITING_PLAYERS, "t4", "me", "bot");

    private final PlayerRooms mine = PlayerRooms.of(ME, List.of(challengeRoom, rematchRoom, launched, shared, bot));

    @Test
    void only_waiting_rooms_of_a_challenge_or_shared_are_kept() {
        assertThat(mine.challengeRooms()).containsExactly(challengeRoom, rematchRoom);
        assertThat(mine.sharedRooms()).containsExactly(shared);
        assertThat(mine.all()).containsExactly(challengeRoom, rematchRoom, shared);
    }

    @Test
    void the_other_player_is_absent_from_a_shared_room_nobody_joined() {
        assertThat(mine.opponentOf(rematchRoom)).contains("bob");
        assertThat(mine.opponentOf(shared)).isEmpty();
    }
}
