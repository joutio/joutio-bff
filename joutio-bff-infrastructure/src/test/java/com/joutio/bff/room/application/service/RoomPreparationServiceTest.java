package com.joutio.bff.room.application.service;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateBotRoomRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateChallengeRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateSharedRoomRequest;
import com.joutio.bff.room.FakeDuelistPort;
import com.joutio.bff.room.domain.model.GameSeat;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les créations lisent le duelliste et ce qu'elles visent puis laissent l'agrégat décider. */
class RoomPreparationServiceTest {

    private final FakeDuelistPort duelists = new FakeDuelistPort();

    private final RoomPreparationService service = new RoomPreparationService(duelists);

    @Test
    void a_challenge_reads_no_game_unless_it_is_a_rematch() {
        RoomCommand.CreateRoomCommand command =
                service.challenge(new CreateChallengeRequest("topic-1", "opponent-1", null).toCommand(TestSessions.player("user-1"))).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.CHALLENGE);
        assertThat(duelists.rematchReads).isEmpty();
    }

    @Test
    void a_rematch_reads_its_source_game() {
        duelists.rematch = Optional.of(new RematchSource(new GameIdentifier("game-1"), List.of(
                new GameSeat(new PlayerIdentifier("user-1"), false),
                new GameSeat(new PlayerIdentifier("opponent-1"), false))));

        CreateChallengeRequest rematch = new CreateChallengeRequest("topic-1", "opponent-1", "game-1");
        RoomCommand.CreateRoomCommand command = service.challenge(rematch.toCommand(TestSessions.player("user-1"))).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.REMATCH);
        assertThat(duelists.rematchReads).containsExactly(new GameIdentifier("game-1"));
    }

    @Test
    void a_shared_room_refused_by_the_duelist_is_never_sent() {
        duelists.openRooms.add(OpenRoom.of(
                TestRooms.room("room-1", "user-1", null, "topic-1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS)));

        assertThatThrownBy(() -> service.open(new CreateSharedRoomRequest("topic-1").toCommand(TestSessions.player("user-1"))).join())
                .cause().is(problem(BffError.ROOM_ALREADY_OPEN_ON_TOPIC));
    }

    @Test
    void a_bot_room_is_prepared_on_a_playable_topic() {
        RoomCommand.CreateRoomCommand command =
                service.open(new CreateBotRoomRequest("topic-1", null).toCommand(TestSessions.player("user-1"))).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.BOT);
    }
}
