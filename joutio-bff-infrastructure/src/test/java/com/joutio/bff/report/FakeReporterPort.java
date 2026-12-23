package com.joutio.bff.report;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Faux {@link ReporterPort} : le signalant restauré avec les cibles de la commande que le test a déposées. */
public final class FakeReporterPort implements ReporterPort {

    public final Map<UserIdentifier, ReportedPlayer> players = new HashMap<>();
    public final Map<GameIdentifier, PlayedGame> games = new HashMap<>();

    @Override
    public CompletableFuture<Reporter> reporter(ReportPlayerCommand command) {
        ReportTargets targets = new ReportTargets(found(players.get(command.targetId())), game(command.gameId()));
        return CompletableFuture.completedFuture(Reporter.restore(command.reporterId(), targets));
    }

    private List<PlayedGame> game(@Nullable GameIdentifier gameId) {
        if (gameId == null) {
            return List.of();
        }
        return found(games.get(gameId));
    }

    private static <T> List<T> found(@Nullable T target) {
        return Optional.ofNullable(target).stream().toList();
    }
}
