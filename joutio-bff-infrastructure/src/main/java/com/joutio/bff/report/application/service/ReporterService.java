package com.joutio.bff.report.application.service;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.in.ReportPlayerUseCase;
import com.joutio.bff.report.application.port.in.ReportQuestionUseCase;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Le signalant : chaque commande ({@code report-question}, {@code report-player}) charge le {@link Reporter} pour
 * elle, le fait juger, et rend la commande de theme ou d'identity qu'il a rédigée.
 */
@Service
public class ReporterService implements ReportQuestionUseCase, ReportPlayerUseCase {

    private final ReporterPort reporters;

    public ReporterService(ReporterPort reporters) {
        this.reporters = reporters;
    }

    @Override
    public CompletableFuture<QuestionReportCommand.ReportQuestionCommand> report(ReportQuestionCommand command) {
        return reporters.reporter(command).thenApply(reporter -> reporter.handle(command));
    }

    @Override
    public CompletableFuture<UserReportCommand.ReportUserCommand> report(ReportPlayerCommand command) {
        return reporters.reporter(command).thenApply(reporter -> reporter.handle(command));
    }
}
