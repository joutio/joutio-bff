package com.joutio.bff.report.application.port.in;

import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire un signalement de question : son fil, que le client ne connaît pas, pour le traiter. */
@PrimaryPort
public interface ReadQuestionReportUseCase {

    /** Le signalement ; {@code 404} pour un signalement inconnu. */
    CompletableFuture<QuestionReport> questionReport(QuestionReportIdentifier reportId);
}
