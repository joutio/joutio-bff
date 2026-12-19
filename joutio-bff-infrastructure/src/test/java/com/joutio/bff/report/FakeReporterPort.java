package com.joutio.bff.report;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReporterCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Faux {@link ReporterPort} : le signalant restauré avec les cibles de la commande que le test a déposées. */
public final class FakeReporterPort implements ReporterPort {

    public final Map<QuestionIdentifier, ReportedQuestion> questions = new HashMap<>();
    public final Map<UserIdentifier, ReportedPlayer> players = new HashMap<>();
    public final Map<GameIdentifier, PlayedGame> games = new HashMap<>();

    @Override
    public CompletableFuture<Reporter> reporter(ReporterCommand command) {
        ReportTargets targets = switch (command) {
            case ReportQuestionCommand question -> new ReportTargets(
                    found(questions.get(question.questionId())),
                    List.of(),
                    game(question.gameId()));
            case ReportPlayerCommand player -> new ReportTargets(
                    List.of(),
                    found(players.get(player.targetId())),
                    game(player.gameId()));
        };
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
