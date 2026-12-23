package com.joutio.bff.report.application.service;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.in.ReportPlayerUseCase;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.identity.domain.command.UserReportCommand;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Le signalant d'un joueur ({@code report-player}) : la commande charge le {@link Reporter}, le fait juger, et rend la
 * commande d'identity qu'il a rédigée.
 */
@Service
public class ReporterService implements ReportPlayerUseCase {

    private final ReporterPort reporters;

    public ReporterService(ReporterPort reporters) {
        this.reporters = reporters;
    }

    @Override
    public CompletableFuture<UserReportCommand.ReportUserCommand> report(ReportPlayerCommand command) {
        return reporters.reporter(command).thenApply(reporter -> reporter.handle(command));
    }
}
