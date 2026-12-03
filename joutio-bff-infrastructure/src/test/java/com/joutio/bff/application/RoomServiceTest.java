package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.TestUserBlocks;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.progression.domain.model.ProgressionResponse;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.progression.domain.model.TopicProgressResponse;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.theme.domain.query.TopicQuery;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import com.joutio.player.domain.model.ProfileSettingsResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.progression.domain.query.ProgressionQuery;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Vérifie que la façade prépare le snapshot de profil dans la commande d'apparition (aucune I/O de
 * résolution des joueurs côté saga salle).
 */
class RoomServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final DuelCreationGuard duelCreationGuard = mock(DuelCreationGuard.class);

    private final RoomService service =
            new RoomService(queryGateway, commandGateway, TestUserBlocks.none(), duelCreationGuard);

    @Test
    void create_refusedBeforeCommandWhenDuelGuardRejects() {
        when(duelCreationGuard.ensureRoomAllowed("user-1", "topic-1"))
                .thenReturn(
                        CompletableFuture.failedFuture(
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
        assertThat(command.vsBot()).isTrue();
    }

    @Test
    void join_preparesPlayerSnapshotInCommand() {
        stubRoom();
        player();
        answer(ProgressionQuery.GetPlayerProgressionQuery.class, CompletableFuture.completedFuture(progress()));
        answer(ProgressionQuery.GetTopicProgressQuery.class,
                CompletableFuture.completedFuture(new TopicProgressResponse("player-1", "topic-1", 1_200, 5, 1)));
        when(commandGateway.send(any(RoomCommand.JoinRoomCommand.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        service.join("room-1", "user-1", "s1").join();

        ArgumentCaptor<RoomCommand.JoinRoomCommand> captor =
                ArgumentCaptor.forClass(RoomCommand.JoinRoomCommand.class);
        verify(commandGateway).send(captor.capture());
        RoomCommand.JoinRoomCommand command = captor.getValue();
        assertThat(command.roomId()).isEqualTo("room-1");
        assertThat(command.playerId()).isEqualTo("user-1");
        assertThat(command.player().playerName()).isEqualTo("Alice");
        assertThat(command.player().language()).isEqualTo(Language.FR);
        assertThat(command.player().rating()).isEqualTo(842);
        assertThat(command.player().topicXp()).isEqualTo(1_200);
    }

    @Test
    void join_fallsBackToNeutralProgressionWhenMissing() {
        stubRoom();
        player();
        answer(ProgressionQuery.GetPlayerProgressionQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no progression")));
        answer(ProgressionQuery.GetTopicProgressQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no topic progression")));
        when(commandGateway.send(any(RoomCommand.JoinRoomCommand.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        service.join("room-1", "user-1", "s1").join();

        ArgumentCaptor<RoomCommand.JoinRoomCommand> captor =
                ArgumentCaptor.forClass(RoomCommand.JoinRoomCommand.class);
        verify(commandGateway).send(captor.capture());
        assertThat(captor.getValue().player().rating()).isNull();
        assertThat(captor.getValue().player().topicXp()).isZero();
    }

    private void player() {
        answer(ProfileQuery.GetProfileQuery.class, CompletableFuture.completedFuture(profile()));
        answer(ProfileQuery.GetProfileSettingsQuery.class, CompletableFuture.completedFuture(
                new ProfileSettingsResponse("user-1", Language.FR, List.of(), false, false, 1)));
    }

    @SuppressWarnings("unchecked")
    private void answer(Class<?> query, CompletableFuture<?> result) {
        when(queryGateway.query(org.mockito.ArgumentMatchers.isA(query), any(ResponseType.class)))
                .thenReturn((CompletableFuture<Object>) result);
    }

    private void stubRoom() {
        when(queryGateway.query(any(RoomQuery.GetRoomQuery.class), any(ResponseType.class)))
                .thenReturn(
                        CompletableFuture.completedFuture(
                                Room.builder()
                                        .roomId("room-1")
                                        .topicId("topic-1")
                                        .initiatorId("user-1")
                                        .status(RoomStatus.WAITING_PLAYERS)
                                        .createdAt(Instant.now())
                                        .expiresAt(Instant.now().plusSeconds(3600))
                                        .updatedAt(Instant.now())
                                        .build()));
    }

    private static ProfileResponse profile() {
        return profile("user-1", "Alice", "FR");
    }

    private static ProfileResponse profile(String userId, String pseudonym, String country) {
        return new ProfileResponse(userId, pseudonym, null, country, null, null, null, 1);
    }

    private static ProgressionResponse progress() {
        return progress("user-1", 842, 10);
    }

    private static ProgressionResponse progress(String userId, int rating, int ratedGames) {
        return new ProgressionResponse(userId, rating, rating, ratedGames, List.of(), 10, 6, 3, 1, 900, 2, 4, 1);
    }

    @org.junit.jupiter.api.BeforeEach
    void publishedTopic() {
        org.mockito.Mockito.lenient()
                .when(
                        queryGateway.query(
                                org.mockito.ArgumentMatchers.any(
                                        com.joutio.theme.domain.query.TopicQuery.GetTopicByIdQuery
                                                .class),
                                org.mockito.ArgumentMatchers.any(
                                        org.axonframework.messaging.responsetypes.ResponseType
                                                .class)))
                .thenReturn(
                        java.util.concurrent.CompletableFuture.completedFuture(
                                com.joutio.theme.domain.model.Topic.builder()
                                        .topicId("topic-1")
                                        .status(com.joutio.theme.domain.model.TopicStatus.PUBLISHED)
                                        .build()));
    }
}
