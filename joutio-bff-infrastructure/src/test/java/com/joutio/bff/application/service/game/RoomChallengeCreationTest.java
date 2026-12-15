package com.joutio.bff.application.service.game;

import com.joutio.bff.application.policy.DuelCreationGuard;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Création d'un défi ({@code create-challenge}) : contrôles de l'adversaire, garde, et validation de la revanche
 * ({@code gameId} : participation du lanceur, duel entre humains, cohérence de l'adversaire). La salle naît
 * {@code INVITED} côté matchmaking.
 */
@SuppressWarnings("unchecked")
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
        TestRooms.publishedTopics(queryGateway);
        PlayerProfile profile = new PlayerProfile(
                new com.joutio.player.domain.identifier.PlayerIdentifier(OPPONENT),
                new Pseudonym("Opponent"),
                null,
                null,
                null,
                null,
                null,
                1);
        when(queryGateway.query(any(ProfileQuery.GetProfileQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(profile));
        opponent(AccountStatus.ACTIVE);
        when(duelCreationGuard.ensureChallengeAllowed(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    private void opponent(AccountStatus status) {
        UserStatus account = new UserStatus(new UserIdentifier(OPPONENT), status, null, false, null, 1);
        when(queryGateway.query(any(UserQuery.GetUserStatusQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(account));
    }

    @Test
    void create_normalChallenge_skipsRematchValidation() {
        RoomCommand.CreateRoomCommand command = service.challenge(CHALLENGER, request(OPPONENT, null)).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.CHALLENGE);
        assertThat(command.initiatorId()).isEqualTo(new PlayerIdentifier(CHALLENGER));
        assertThat(command.inviteeId()).isEqualTo(new PlayerIdentifier(OPPONENT));
        assertThat(command.sourceGameId()).isNull();
        verify(queryGateway, never()).query(any(GameQuery.GetGameQuery.class), any(ResponseType.class));
    }

    @Test
    void create_refusedWhenOpponentDeleted() {
        opponent(AccountStatus.DELETED);

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.CHALLENGE_OPPONENT_DELETED));
    }

    @Test
    void create_rematch_opensARematchRoomWithItsSourceGame() {
        Game game = game(CHALLENGER, OPPONENT, PlayerType.HUMAN);
        stubGame(game);

        RoomCommand.CreateRoomCommand command = service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join();

        assertThat(command.origin()).isEqualTo(RoomOrigin.REMATCH);
        assertThat(command.sourceGameId()).isEqualTo(new com.joutio.matchmaking.domain.identifier.GameIdentifier("game-1"));
    }

    @Test
    void create_refusedBeforeCommandWhenDuelGuardRejects() {
        when(duelCreationGuard.ensureChallengeAllowed(CHALLENGER, OPPONENT, "topic-1"))
                .thenReturn(CompletableFuture.failedFuture(
                        BffError.CHALLENGE_ALREADY_PENDING.problem()
                                .with("topicId", "topic-1")
                                .with("opponentId", OPPONENT)));

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, null)).join())
                .cause().is(problem(BffError.CHALLENGE_ALREADY_PENDING));
    }

    @Test
    void create_rematch_refusedWhenChallengerDidNotPlay() {
        Game game = game("someone-else", OPPONENT, PlayerType.HUMAN);
        stubGame(game);

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.REMATCH_NOT_ALLOWED));
    }

    @Test
    void create_rematch_refusedForBotGame() {
        Game game = game(CHALLENGER, "bot-1", PlayerType.BOT);
        stubGame(game);

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request(OPPONENT, "game-1")).join())
                .cause().is(problem(BffError.INVALID_REMATCH));
    }

    @Test
    void create_rematch_refusedOnOpponentMismatch() {
        Game game = game(CHALLENGER, OPPONENT, PlayerType.HUMAN);
        stubGame(game);

        assertThatThrownBy(() -> service.challenge(CHALLENGER, request("other-1", "game-1")).join())
                .cause().is(problem(BffError.INVALID_REMATCH));
    }

    private void stubGame(Game game) {
        when(queryGateway.query(any(GameQuery.GetGameQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(game));
    }

    private static RoomService.ChallengeRequest request(String opponentId, @Nullable String gameId) {
        return new RoomService.ChallengeRequest("topic-1", opponentId, gameId);
    }

    private static Game game(String player1Id, String player2Id, PlayerType secondType) {
        List<GameParticipant> participants = List.of(
                participant(player1Id, PlayerType.HUMAN),
                participant(player2Id, secondType));
        Game game = mock(Game.class);
        when(game.gameId()).thenReturn(new GameIdentifier("game-1"));
        when(game.status()).thenReturn(GameStatus.FINISHED);
        when(game.participants()).thenReturn(participants);
        return game;
    }

    private static GameParticipant participant(String playerId, PlayerType type) {
        GameParticipant participant = mock(GameParticipant.class);
        when(participant.playerId()).thenReturn(new com.joutio.game.domain.identifier.PlayerIdentifier(playerId));
        when(participant.type()).thenReturn(type);
        return participant;
    }
}
