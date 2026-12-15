package com.joutio.bff.application.service.player;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.domain.model.GameRules;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Signalements de joueurs : préparation de {@code report-player}, déposé par un joueur. */
@Component
@Service
public class UserReportService {

    /** Corps de {@code report-player} : au moins un motif ; {@code gameId}, la partie où l'adversaire a été joué. */
    public record ReportPlayerRequest(@NotBlank String userId,
                                      @NotEmpty Set<UserReportReason> reasons,
                                      @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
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
        if (targetUserId.equals(reporterId)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Un joueur ne peut pas se signaler lui-même")
                    .with("targetUserId", targetUserId);
        }
        if (JoutioConstants.SYSTEM_USER_ID.equals(targetUserId)) {
            throw BffError.PROTECTED_ACCOUNT.problem().with("userId", targetUserId);
        }
        Instant reportedAt = Instant.now();
        UserIdentifier target = new UserIdentifier(targetUserId);
        CompletableFuture<@Nullable Game> gameFuture = game(request.gameId());
        CompletableFuture<@Nullable PlayerProfile> profileFuture = queryGateway.query(
                        new ProfileQuery.GetProfileQuery(new com.joutio.player.domain.identifier.PlayerIdentifier(targetUserId)),
                        QueryResponseTypes.instanceOf(PlayerProfile.class))
                .exceptionally(_ -> null);
        CompletableFuture<UserAccount> targetFuture = queryGateway.query(
                new UserQuery.GetUserQuery(target),
                QueryResponseTypes.instanceOf(UserAccount.class));

        return CompletableFuture.allOf(targetFuture, gameFuture, profileFuture).thenApply(_ -> {
            UserAccount account = targetFuture.join();
            if (account == null) {
                throw new UserProblems.UserNotFoundProblem(target);
            }
            if (account.status() == AccountStatus.DELETED) {
                throw BffError.USER_REPORT_TARGET_DELETED.problem().with("targetUserId", targetUserId);
            }
            Game game = gameFuture.join();
            validateGame(game, targetUserId, reporterId);
            UserReportContext context = UserReportContext.PROFILE;
            GameIdentifier gameId = null;
            if (game != null) {
                context = UserReportContext.GAME;
                gameId = new GameIdentifier(game.gameId().value());
            }
            UserIdentifier reporter = new UserIdentifier(reporterId);
            return new UserReportCommand.ReportUserCommand(
                    UserReportThreadIdentifier.between(target, reporter),
                    new UserReportIdentifier(UUID.randomUUID().toString()),
                    target,
                    reporter,
                    new UserReportReasons(request.reasons()),
                    comment(request.comment()),
                    context,
                    gameId,
                    snapshot(profileFuture.join()),
                    reportedAt);
        });
    }

    private CompletableFuture<@Nullable Game> game(@Nullable String gameId) {
        if (gameId == null || gameId.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        return queryGateway.query(
                        new GameQuery.GetGameQuery(new com.joutio.game.domain.identifier.GameIdentifier(gameId)),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> GameRules.found(game, gameId));
    }

    /** La partie éventuelle est terminée, et le signalé y était l'adversaire du signalant. */
    private static void validateGame(@Nullable Game game, String targetUserId, String reporterId) {
        if (game == null) {
            return;
        }
        if (game.status() != GameStatus.FINISHED) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("La partie n'est pas terminée")
                    .with("targetUserId", targetUserId);
        }
        if (!plays(game, reporterId)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur n'a pas participé à cette partie")
                    .with("targetUserId", targetUserId);
        }
        if (!plays(game, targetUserId)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur signalé n'est pas l'adversaire de cette partie")
                    .with("targetUserId", targetUserId);
        }
    }

    private static boolean plays(Game game, String playerId) {
        for (GameParticipant participant : game.participants()) {
            if (participant.playerId().value().equals(playerId)) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable UserReportSnapshot snapshot(@Nullable PlayerProfile profile) {
        if (profile == null) {
            return null;
        }
        String avatarOptions = null;
        if (profile.avatarOptions() != null) {
            avatarOptions = profile.avatarOptions().value();
        }
        return new UserReportSnapshot(profile.pseudonym().value(), avatarOptions);
    }

    private static @Nullable ReportComment comment(@Nullable String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return new ReportComment(comment);
    }
}
