package com.joutio.bff.report.application.service;

import com.joutio.bff.report.application.aggregate.ReporterAggregate;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReporterSnapshot;
import com.joutio.bff.report.domain.port.in.ReportPlayerUseCase;
import com.joutio.bff.report.domain.port.out.ReporterPort;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Signalements de joueurs : préparation de {@code report-player}. {@link ReporterAggregate} refuse d'abord une cible
 * interdite sans rien lire, puis, le joueur visé et la partie éventuelle lus en parallèle, décide et rédige la commande.
 */
@Service
public class UserReportService implements ReportPlayerUseCase {

    private final ReporterPort reporters;

    public UserReportService(ReporterPort reporters) {
        this.reporters = reporters;
    }

    @Override
    public CompletableFuture<UserReportCommand.ReportUserCommand> report(ReportPlayerCommand command) {
        ReporterAggregate reporter = ReporterAggregate.from(new ReporterSnapshot(command.reporterId()));
        UserIdentifier targetId = command.targetId();
        reporter.requireReportable(targetId);
        Instant reportedAt = Instant.now();
        CompletableFuture<Optional<ReportedPlayer>> target = reporters.player(targetId);
        CompletableFuture<Optional<PlayedGame>> game = game(command.gameId());
        return target.thenCombine(game, (found, played) -> {
            ReportedPlayer reported = found.orElseThrow(() -> new UserProblems.UserNotFoundProblem(targetId));
            return reporter.reportPlayer(command, reported, played, reportedAt);
        });
    }

    /** La partie d'où part le signalement ; vide pour un signalement depuis la fiche, {@code 404} si inconnue. */
    private CompletableFuture<Optional<PlayedGame>> game(@Nullable GameIdentifier gameId) {
        if (gameId == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return reporters.game(gameId).thenApply(found -> {
            PlayedGame played = found.orElseThrow(() -> new GameProblems.GameNotFoundProblem(gameId));
            return Optional.of(played);
        });
    }
}
