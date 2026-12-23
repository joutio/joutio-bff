package com.joutio.bff.report.infrastructure.out.reporter;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Compose ce que lit le signalement d'un joueur, par le bus de requêtes : compte (identity) et profil (player) du
 * joueur visé, partie (game). Traduit les records servis en value objects du contexte report.
 */
@Component
@SecondaryAdapter
public class ReporterAdapter implements ReporterPort {

    private final QueryGateway queryGateway;

    public ReporterAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Reporter> reporter(ReportPlayerCommand command) {
        CompletableFuture<List<ReportedPlayer>> players = player(command.targetId());
        CompletableFuture<List<PlayedGame>> games = command.gameId() == null
                ? CompletableFuture.completedFuture(List.of())
                : game(command.gameId());
        return players.thenCombine(games, (targets, played) -> Reporter.restore(
                command.reporterId(),
                new ReportTargets(targets, played)));
    }

    /** Un profil absent ou illisible ne bloque pas le signalement : il part sans instantané. */
    private CompletableFuture<List<ReportedPlayer>> player(UserIdentifier targetId) {
        CompletableFuture<@Nullable UserAccount> account = queryGateway.query(
                new UserQuery.GetUserQuery(targetId),
                QueryResponseTypes.instanceOf(UserAccount.class));
        CompletableFuture<@Nullable PlayerProfile> profile = queryGateway.query(
                        new ProfileQuery.GetProfileQuery(new PlayerIdentifier(targetId.value())),
                        QueryResponseTypes.instanceOf(PlayerProfile.class))
                .exceptionally(_ -> null);
        return account.thenCombine(profile, (found, publicProfile) -> {
            if (found == null) {
                return List.<ReportedPlayer>of();
            }
            return List.of(new ReportedPlayer(targetId, found.status(), profileSnapshot(publicProfile)));
        });
    }

    /** La partie ; aucune tant que game ne l'a pas projetée. */
    private CompletableFuture<List<PlayedGame>> game(GameIdentifier gameId) {
        return queryGateway.query(
                        new GameQuery.GetGameQuery(gameId),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> Optional.ofNullable(game).map(ReporterAdapter::playedGame).stream().toList());
    }

    private static @Nullable UserReportSnapshot profileSnapshot(@Nullable PlayerProfile profile) {
        if (profile == null) {
            return null;
        }
        return new UserReportSnapshot(profile.pseudonym().value());
    }

    private static PlayedGame playedGame(Game game) {
        Set<UserIdentifier> participants = game.participants()
                .stream()
                .map(ReporterAdapter::userOf)
                .collect(Collectors.toSet());
        return new PlayedGame(game.gameId(), game.status(), participants);
    }

    private static UserIdentifier userOf(GameParticipant participant) {
        return new UserIdentifier(participant.playerId().value());
    }
}
