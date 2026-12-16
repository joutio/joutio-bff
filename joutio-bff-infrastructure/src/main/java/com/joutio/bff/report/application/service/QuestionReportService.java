package com.joutio.bff.report.application.service;

import com.joutio.bff.report.application.aggregate.ReporterAggregate;
import com.joutio.bff.report.domain.command.ReportQuestionCommand;
import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.bff.report.domain.model.ReporterSnapshot;
import com.joutio.bff.report.domain.port.in.LocateQuestionReportUseCase;
import com.joutio.bff.report.domain.port.in.ReadQuestionReportUseCase;
import com.joutio.bff.report.domain.port.in.ReportQuestionUseCase;
import com.joutio.bff.report.domain.port.out.ReporterPort;
import com.joutio.bff.report.domain.port.out.ThemeReadPort;
import com.joutio.bff.report.domain.query.ReportLocation;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.exception.QuestionProblems;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Signalements de questions : préparation de {@code report-question} (la question et la partie lues en parallèle,
 * puis {@link ReporterAggregate} décide et rédige la commande), emplacement d'un signalement pour le lien d'une
 * notification, et lecture d'un signalement pour son traitement par la console.
 */
@Service
public class QuestionReportService
        implements ReportQuestionUseCase, LocateQuestionReportUseCase, ReadQuestionReportUseCase {

    private final ReporterPort reporters;
    private final ThemeReadPort theme;

    public QuestionReportService(ReporterPort reporters, ThemeReadPort theme) {
        this.reporters = reporters;
        this.theme = theme;
    }

    @Override
    public CompletableFuture<QuestionReportCommand.ReportQuestionCommand> report(ReportQuestionCommand command) {
        Instant reportedAt = Instant.now();
        ReporterAggregate reporter = ReporterAggregate.from(new ReporterSnapshot(command.reporterId()));
        QuestionIdentifier questionId = command.questionId();
        GameIdentifier gameId = command.gameId();
        CompletableFuture<ReportedQuestion> question = reporters.question(questionId)
                .thenApply(found -> found.orElseThrow(
                        () -> new QuestionProblems.QuestionNotFoundProblem(questionId.value())));
        CompletableFuture<PlayedGame> game = reporters.game(gameId)
                .thenApply(found -> found.orElseThrow(() -> new GameProblems.GameNotFoundProblem(gameId)));
        return question.thenCombine(game, (reported, played) ->
                reporter.reportQuestion(command, reported, played, reportedAt));
    }

    @Override
    public CompletableFuture<ReportLocation> locate(LocateQuestionReportQuery query) {
        return questionReport(query.reportId()).thenApply(ReportLocation::of);
    }

    @Override
    public CompletableFuture<QuestionReport> questionReport(QuestionReportIdentifier reportId) {
        return theme.questionReport(reportId).thenApply(report -> {
            if (report == null) {
                throw new QuestionReportProblems.QuestionReportNotFoundProblem(reportId.value());
            }
            return report;
        });
    }
}
