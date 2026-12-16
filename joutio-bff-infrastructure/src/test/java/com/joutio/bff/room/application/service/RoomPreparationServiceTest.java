package com.joutio.bff.room.application.service;

import com.joutio.bff.session.TestSessions;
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
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.model.PlayerInterests;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.progression.domain.model.EloRating;
import com.joutio.progression.domain.model.Xp;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Les créations lisent le duelliste et ce qu'elles visent puis laissent l'agrégat décider ; l'entrée prépare
 * l'instantané du joueur dans la commande : aucune lecture côté salle.
 */
class RoomPreparationServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final FakeDuelistPort duelists = new FakeDuelistPort();

    private final RoomPreparationService service = TestRooms.service(queryGateway, commandGateway, duelists);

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

    @Test
    void entering_a_room_of_an_unpublished_topic_is_refused() {
        stubRoom();
        duelists.topicStatus = TopicStatus.DRAFT;

        assertThatThrownBy(() -> service.enter(new RoomIdentifier("room-1"), new PlayerIdentifier("user-1")).join())
                .cause().isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
    }

    @Test
    void enter_preparesThePlayerSnapshotInTheCommand() {
        stubRoom();
        player();
        DuelProgress progress = mock(DuelProgress.class);
        when(progress.rating()).thenReturn(new EloRating(842));
        answer(ProgressionQuery.GetDuelProgressQuery.class, CompletableFuture.completedFuture(progress));
        TopicProgress topicProgress = mock(TopicProgress.class);
        when(topicProgress.xp()).thenReturn(new Xp(1_200));
        answer(ProgressionQuery.GetTopicProgressQuery.class, CompletableFuture.completedFuture(topicProgress));
        when(commandGateway.send(any(RoomCommand.EnterRoomCommand.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        service.enter(new RoomIdentifier("room-1"), new PlayerIdentifier("user-1")).join();

        RoomCommand.EnterRoomCommand command = sentEnter();
        assertThat(command.roomId()).isEqualTo(new RoomIdentifier("room-1"));
        assertThat(command.playerId()).isEqualTo(new PlayerIdentifier("user-1"));
        assertThat(command.player().name().value()).isEqualTo("Alice");
        assertThat(command.player().language()).isEqualTo(Language.FR);
        assertThat(command.player().rating()).isEqualTo(new Rating(842));
        assertThat(command.player().topicXp()).isEqualTo(new TopicXp(1_200));
    }

    @Test
    void enter_fallsBackToNeutralProgressionWhenMissing() {
        stubRoom();
        player();
        answer(ProgressionQuery.GetDuelProgressQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no progression")));
        answer(ProgressionQuery.GetTopicProgressQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no topic progression")));
        when(commandGateway.send(any(RoomCommand.EnterRoomCommand.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        service.enter(new RoomIdentifier("room-1"), new PlayerIdentifier("user-1")).join();

        RoomCommand.EnterRoomCommand command = sentEnter();
        assertThat(command.player().rating()).isNull();
        assertThat(command.player().topicXp()).isEqualTo(new TopicXp(0));
    }

    private RoomCommand.EnterRoomCommand sentEnter() {
        ArgumentCaptor<RoomCommand.EnterRoomCommand> captor = ArgumentCaptor.forClass(RoomCommand.EnterRoomCommand.class);
        verify(commandGateway).send(captor.capture());
        return captor.getValue();
    }

    private void player() {
        PlayerProfile profile = new PlayerProfile(
                new com.joutio.player.domain.identifier.PlayerIdentifier("user-1"),
                new Pseudonym("Alice"),
                null,
                null,
                null,
                null,
                null,
                1);
        PlayerSettings settings = new PlayerSettings(
                new com.joutio.player.domain.identifier.PlayerIdentifier("user-1"),
                Language.FR,
                PlayerInterests.none(),
                false,
                null,
                1);
        answer(ProfileQuery.GetProfileQuery.class, CompletableFuture.completedFuture(profile));
        answer(ProfileQuery.GetProfileSettingsQuery.class, CompletableFuture.completedFuture(settings));
    }

    @SuppressWarnings("unchecked")
    private void answer(Class<?> query, CompletableFuture<?> result) {
        when(queryGateway.query(isA(query), any(ResponseType.class)))
                .thenReturn((CompletableFuture<Object>) result);
    }

    private void stubRoom() {
        answer(RoomQuery.GetRoomQuery.class, CompletableFuture.completedFuture(
                TestRooms.room("room-1", "user-1", null, "topic-1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS)));
    }
}
