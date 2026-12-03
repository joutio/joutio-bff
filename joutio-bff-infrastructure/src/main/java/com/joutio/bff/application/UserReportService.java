package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.player.domain.query.ProfileQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportRules;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.model.ProfileResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Signalements de joueurs : dépôt par un joueur, lecture et résolution par l'administration.
 */
@Service
public class UserReportService {

    /** Corps de {@code report-player} : au moins un motif ; {@code gameId}, la partie où l'adversaire a été joué. */
    public record ReportPlayerRequest(@NotBlank String userId, @NotEmpty Set<UserReportReason> reasons,
                                      @Nullable @Size(max = UserReportRules.MAX_COMMENT_LENGTH) String comment,
                                      @Nullable String gameId) {
    }

    private final QueryGateway queryGateway;

    public UserReportService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /**
     * Prépare {@code report-player} : le joueur visé existe et n'est pas supprimé, la partie éventuelle est terminée
     * et les opposait ; le signalement porte un instantané du profil visé.
     */
    public CompletableFuture<UserReportCommand.ReportUserCommand> report(String reporterId,
                                                                         ReportPlayerRequest request) {
        String targetUserId = request.userId();
        if (Objects.equals(targetUserId, reporterId)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Un joueur ne peut pas se signaler lui-même")
                    .with("targetUserId", targetUserId);
        }
        if (JoutioConstants.SYSTEM_USER_ID.equals(targetUserId)) {
            throw BffError.PROTECTED_ACCOUNT.problem().with("userId", targetUserId);
        }
        Instant reportedAt = Instant.now();
        CompletableFuture<Boolean> targetExistsFuture = queryGateway.query(
                new UserQuery.UserExistsByIdQuery(targetUserId),
                QueryResponseTypes.instanceOf(Boolean.class));
        CompletableFuture<Game> gameFuture = request.gameId() == null || request.gameId().isBlank()
                ? CompletableFuture.completedFuture(null)
                : queryGateway.query(new GameQuery.GetGameQuery(request.gameId()),
                                QueryResponseTypes.instanceOf(Game.class))
                        .thenApply(game -> GameService.found(game, request.gameId()));
        CompletableFuture<ProfileResponse> profileFuture = queryGateway.query(
                        new ProfileQuery.GetProfileQuery(targetUserId), QueryResponseTypes.instanceOf(ProfileResponse.class))
                .exceptionally(_ -> null);
        CompletableFuture<PlayerStatusResponse> targetStatusFuture = queryGateway.query(
                        new UserQuery.GetPlayerStatusQuery(targetUserId),
                        QueryResponseTypes.instanceOf(PlayerStatusResponse.class))
                .exceptionally(_ -> null);

        return CompletableFuture.allOf(
                        targetExistsFuture, gameFuture, profileFuture, targetStatusFuture)
                .thenApply(_ -> {
            if (!Boolean.TRUE.equals(targetExistsFuture.join())) {
                throw new UserProblems.UserNotFoundProblem(targetUserId);
            }
            PlayerStatusResponse targetStatus = targetStatusFuture.join();
            if (targetStatus != null && targetStatus.status() == AccountStatus.DELETED) {
                throw BffError.USER_REPORT_TARGET_DELETED.problem().with("targetUserId", targetUserId);
            }
            Game game = gameFuture.join();
            validateGame(game, targetUserId, reporterId);

            ProfileResponse profile = profileFuture.join();
            UserReportSnapshot snapshot = profile == null
                    ? null
                    : new UserReportSnapshot(profile.pseudonym(), profile.avatarOptions());
            UserReportContext context = game == null ? UserReportContext.PROFILE : UserReportContext.GAME;
            String gameId = game == null ? null : game.gameId();
            String threadId = UserReportRules.threadId(targetUserId, reporterId);

            return new UserReportCommand.ReportUserCommand(threadId, targetUserId, reporterId, request.reasons(),
                    normalizeComment(request.comment()), context, gameId, snapshot, reportedAt);
        });
    }

    private static void validateGame(Game game, String targetUserId, String reporterId) {
        if (game == null) {
            return;
        }
        if (game.status() != GameStatus.FINISHED) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("La partie n'est pas terminée")
                    .with("targetUserId", targetUserId);
        }
        boolean participant = Objects.equals(reporterId, game.player1Id())
                || Objects.equals(reporterId, game.player2Id());
        if (!participant) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur n'a pas participé à cette partie")
                    .with("targetUserId", targetUserId);
        }
        boolean targetIsOpponent = (Objects.equals(reporterId, game.player1Id())
                && Objects.equals(targetUserId, game.player2Id()))
                || (Objects.equals(reporterId, game.player2Id())
                && Objects.equals(targetUserId, game.player1Id()));
        if (!targetIsOpponent) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur signalé n'est pas l'adversaire de cette partie")
                    .with("targetUserId", targetUserId);
        }
    }

    private static String normalizeComment(String comment) {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }
}
