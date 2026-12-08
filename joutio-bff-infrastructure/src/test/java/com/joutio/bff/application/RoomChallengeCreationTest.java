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

import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.model.RoomOrigin;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.model.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import org.mockito.ArgumentMatchers;

import java.util.concurrent.CompletableFuture;

/**
 * Création d'un défi ({@code POST /api/rooms/challenge}) : contrôles de l'adversaire, garde, et validation de la
 * revanche ({@code gameId} : participation du lanceur, duel entre humains, cohérence de l'adversaire). La salle naît
 * {@code INVITED} côté matchmaking.
 */
class RoomChallengeCreationTest {

    private static final String CHALLENGER = "challenger-1";
    private static final String OPPONENT = "opponent-1";

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final DuelCreationGuard duelCreationGuard = mock(DuelCreationGuard.class);
    private final RoomService service =
            new RoomService(queryGateway, commandGateway, TestUserBlocks.none(), duelCreationGuard);

    @BeforeEach
    void setUp() {
        when(queryGateway.query(any(ProfileQuery.GetProfileQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(
                        new PlayerProfile(OPPONENT, "Opponent", null, null, null, null, null, 1)));
        opponent(AccountStatus.ACTIVE);
        when(duelCreationGuard.ensureChallengeAllowed(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    private void opponent(AccountStatus status) {
        when(queryGateway.query(any(UserQuery.GetUserQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(
                        new User(OPPONENT, "opponent@joutio.test", java.util.Set.of(), java.time.Instant.EPOCH, status,
                                null, null, null, null, null, 1)));
    }

    @Test
    void create_normalChallenge_skipsRematchValidation() {
        RoomCommand.CreateRoomCommand command = service.challenge(CHALLENGER, request(OPPONENT, null)).join();
        assertThat(command.origin()).isEqualTo(RoomOrigin.CHALLENGE);
        assertThat(command.initiatorId()).isEqualTo(CHALLENGER);
        assertThat(command.opponentId()).isEqualTo(OPPONENT);
        assertThat(command.sourceGameId()).isNull();
        verify(queryGateway, never())
                .query(
                        any(GameQuery.GetGameQuery.class),
                        ArgumentMatchers.<ResponseType<Game>>any());
    }

    @Test
    void create_refusedWhenOpponentDeleted() {
        opponent(AccountStatus.DELETED);

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.CHALLENGE_OPPONENT_DELETED));
    }

    @Test
    void create_rematch_opensARematchRoomWithItsSourceGame() {
        stubGame(game(CHALLENGER, OPPONENT, GamePlayerType.HUMAN));

        RoomCommand.CreateRoomCommand command = service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join();
        assertThat(command.origin()).isEqualTo(RoomOrigin.REMATCH);
        assertThat(command.sourceGameId()).isEqualTo("game-1");
    }

    @Test
    void create_refusedBeforeCommandWhenDuelGuardRejects() {
        when(duelCreationGuard.ensureChallengeAllowed(CHALLENGER, OPPONENT, "topic-1"))
                .thenReturn(
                        CompletableFuture.failedFuture(
                                BffError.CHALLENGE_ALREADY_PENDING.problem()
                                        .with("topicId", "topic-1")
                                        .with("opponentId", OPPONENT)));

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, null)).join())
                .cause().is(problem(BffError.CHALLENGE_ALREADY_PENDING));
    }

    @Test
    void create_rematch_refusedWhenChallengerDidNotPlay() {
        stubGame(game("someone-else", OPPONENT, GamePlayerType.HUMAN));

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.REMATCH_NOT_ALLOWED));
    }

    @Test
    void create_rematch_refusedForBotGame() {
        stubGame(game(CHALLENGER, "bot-1", GamePlayerType.BOT));

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.INVALID_REMATCH));
    }

    @Test
    void create_rematch_refusedOnOpponentMismatch() {
        stubGame(game(CHALLENGER, OPPONENT, GamePlayerType.HUMAN));

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request("other-1", "game-1")).join())
                .cause().is(problem(BffError.INVALID_REMATCH));
    }

    private void stubGame(Game game) {
        when(queryGateway.query(
                        any(GameQuery.GetGameQuery.class),
                        ArgumentMatchers.<ResponseType<Game>>any()))
                .thenReturn(CompletableFuture.completedFuture(game));
    }

    private static RoomService.ChallengeRequest request(String opponentId, String gameId) {
        return new RoomService.ChallengeRequest("topic-1", opponentId, gameId);
    }

    private static Game game(String player1Id, String player2Id, GamePlayerType opponent) {
        return Game.builder()
                .gameId("game-1")
                .topicId("topic-1")
                .player1Id(player1Id)
                .player1Name("P1")
                .player2Id(player2Id)
                .player2Name("P2")
                .opponent(opponent)
                .build();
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