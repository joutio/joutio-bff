package com.joutio.bff.application.service.game;

import com.joutio.bff.application.policy.DuelCreationGuard;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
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
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La façade prépare l'instantané du joueur dans la commande d'entrée : aucune lecture côté salle. */
class RoomServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final DuelCreationGuard duelCreationGuard = mock(DuelCreationGuard.class);

    private final RoomService service =
            new RoomService(queryGateway, commandGateway, TestUserBlocks.none(), duelCreationGuard);

    @BeforeEach
    void publishedTopic() {
        TestRooms.publishedTopics(queryGateway);
    }

    @Test
    void create_refusedBeforeCommandWhenDuelGuardRejects() {
        when(duelCreationGuard.ensureRoomAllowed("user-1", "topic-1"))
                .thenReturn(CompletableFuture.failedFuture(
                        BffError.ROOM_ALREADY_OPEN_ON_TOPIC.problem()
                                .with("topicId", "topic-1")
                                .with("roomId", "room-1")));

        assertThatThrownBy(() -> service.room("user-1", new RoomService.RoomRequest("topic-1")).join())
                .cause().is(problem(BffError.ROOM_ALREADY_OPEN_ON_TOPIC));
    }

    @Test
    void createBot_usesBotQuotaWithoutHumanRoomUniqueness() {
        when(duelCreationGuard.ensureBotRoomAllowed("user-1"))
                .thenReturn(CompletableFuture.completedFuture(null));

        RoomCommand.CreateRoomCommand command =
                service.botRoom("user-1", new RoomService.BotRoomRequest("topic-1", null)).join();

        verify(duelCreationGuard).ensureBotRoomAllowed("user-1");
        verify(duelCreationGuard, never()).ensureRoomAllowed(any(), any());
        assertThat(command.origin()).isEqualTo(RoomOrigin.BOT);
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

        service.enter("room-1", "user-1").join();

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

        service.enter("room-1", "user-1").join();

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
