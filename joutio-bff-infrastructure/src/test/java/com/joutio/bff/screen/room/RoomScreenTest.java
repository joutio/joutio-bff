package com.joutio.bff.screen.room;

import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.screen.ScreenFixtures.room;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Le salon : ses places, et le bot d'un entraînement, qui en est l'invité. */
class RoomScreenTest {

    @Test
    void the_bot_of_a_training_is_its_invitee() {
        Room training = room("r1", RoomOrigin.BOT, RoomStatus.WAITING_PLAYERS, "t1", "me", "bot");
        Room shared = room("r2", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t1", "me", "ada");

        assertThat(RoomScreen.playerIds(training)).containsExactly("me", "bot");
        assertThat(RoomScreen.botIds(training)).containsExactly("bot");
        assertThat(RoomScreen.botIds(shared)).isEmpty();
    }

    @Test
    void the_state_lists_each_place_with_its_role_and_presence_at_the_room_version() {
        RoomState state = RoomState.of(room("r1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t1", "me", "ada"));

        assertThat(state.status()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(state.places()).extracting(RoomState.Place::playerId, RoomState.Place::role,
                        RoomState.Place::present)
                .containsExactly(
                        tuple("me", RoomParticipantRole.INITIATOR, false),
                        tuple("ada", RoomParticipantRole.INVITEE, false));
        assertThat(state.version()).isZero();
    }
}
