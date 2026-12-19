package com.joutio.bff.room.application.service;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.room.FakeDuelistPort;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.bff.room.domain.model.GameSeat;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Le duelliste chargé pour chaque commande la juge et rend la commande de matchmaking ; ses refus atteignent l'appelant. */
class DuelistServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final SessionPlayer ME = TestSessions.player("user-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier OPPONENT = new PlayerIdentifier("opponent-1");

    private final FakeDuelistPort duelists = new FakeDuelistPort();
    private final DuelistService service = new DuelistService(duelists);

    @Test
    void a_challenge_reads_no_game_unless_it_is_a_rematch() {
        RoomCommand.CreateRoomCommand command =
                service.challenge(new CreateChallengeCommand(ME, OPPONENT, TOPIC, null, NOW)).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.CHALLENGE);
        assertThat(command.createdAt()).isEqualTo(NOW);
        assertThat(duelists.rematchReads).isEmpty();
    }

    @Test
    void a_rematch_reads_its_source_game() {
        GameIdentifier game = new GameIdentifier("game-1");
        duelists.rematch = Optional.of(new RematchSource(game, List.of(
                new GameSeat(new PlayerIdentifier("user-1"), false),
                new GameSeat(OPPONENT, false))));

        RoomCommand.CreateRoomCommand command =
                service.challenge(new CreateChallengeCommand(ME, OPPONENT, TOPIC, game, NOW)).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.REMATCH);
        assertThat(duelists.rematchReads).containsExactly(game);
    }

    @Test
    void a_shared_room_refused_by_the_duelist_is_never_sent() {
        duelists.openRooms.add(OpenRoom.of(
                TestRooms.room("room-1", "user-1", null, "topic-1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS)));

        assertThatThrownBy(() -> service.open(new CreateSharedRoomCommand(ME, TOPIC, NOW)).join())
                .cause().is(problem(BffError.ROOM_ALREADY_OPEN_ON_TOPIC));
    }

    @Test
    void a_bot_room_is_prepared_on_a_playable_topic() {
        RoomCommand.CreateRoomCommand command = service.open(new CreateBotRoomCommand(ME, TOPIC, null, NOW)).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.BOT);
    }

    @Test
    void matchmaking_is_refused_on_an_unpublished_topic() {
        duelists.topicStatus = TopicStatus.DRAFT;

        assertThatThrownBy(() -> service.enter(new EnterMatchmakingCommand(ME, TOPIC, NOW)).join())
                .cause().isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
    }

    @Test
    void matchmaking_starts_at_the_instant_of_the_command() {
        MatchmakingCommand.StartMatchmakingCommand command =
                service.enter(new EnterMatchmakingCommand(ME, TOPIC, NOW)).join();

        assertThat(command.startedAt()).isEqualTo(NOW);
    }
}
