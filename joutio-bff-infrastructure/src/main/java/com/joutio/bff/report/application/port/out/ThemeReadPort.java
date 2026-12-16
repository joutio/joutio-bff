package com.joutio.bff.report.application.port.out;

import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Les signalements de question, tels que theme les sert. */
@SecondaryPort
public interface ThemeReadPort {

    /** Le signalement, ou {@code null} pour un signalement inconnu. */
    CompletableFuture<QuestionReport> questionReport(QuestionReportIdentifier reportId);
}
