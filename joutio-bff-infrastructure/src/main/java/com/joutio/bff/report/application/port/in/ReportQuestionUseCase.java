package com.joutio.bff.report.application.port.in;

import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Signaler une question jouée ({@code report-question}). */
@PrimaryPort
public interface ReportQuestionUseCase {

    /**
     * Prépare la commande de theme : le joueur a joué cette question dans cette partie terminée ; le signalement porte
     * un instantané de la question telle qu'elle a été jouée, et le créateur du sujet.
     */
    CompletableFuture<QuestionReportCommand.ReportQuestionCommand> report(ReportQuestionCommand command);
}
