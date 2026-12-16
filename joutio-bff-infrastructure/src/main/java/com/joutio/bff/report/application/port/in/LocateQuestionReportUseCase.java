package com.joutio.bff.report.application.port.in;

import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.bff.report.domain.query.ReportLocation;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Situer un signalement de question (lien d'une notification). */
@PrimaryPort
public interface LocateQuestionReportUseCase {

    /** Le sujet et la question du signalement ; {@code 404} pour un signalement inconnu. */
    CompletableFuture<ReportLocation> locate(LocateQuestionReportQuery query);
}
