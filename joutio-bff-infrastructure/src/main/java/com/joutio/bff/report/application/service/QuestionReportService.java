package com.joutio.bff.report.application.service;

import com.joutio.bff.report.application.port.in.LocateQuestionReportUseCase;
import com.joutio.bff.report.application.port.in.ReadQuestionReportUseCase;
import com.joutio.bff.report.application.port.out.ThemeReadPort;
import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.bff.report.domain.model.ReadQuestionReportQuery;
import com.joutio.bff.report.domain.query.ReportLocation;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Les signalements de questions, lus chez theme : emplacement d'un signalement pour le lien d'une notification, et
 * lecture d'un signalement pour son traitement par la console.
 */
@Service
public class QuestionReportService implements LocateQuestionReportUseCase, ReadQuestionReportUseCase {

    private final ThemeReadPort theme;

    public QuestionReportService(ThemeReadPort theme) {
        this.theme = theme;
    }

    @Override
    public CompletableFuture<ReportLocation> locate(LocateQuestionReportQuery query) {
        return questionReport(new ReadQuestionReportQuery(query.reportId())).thenApply(ReportLocation::of);
    }

    @Override
    public CompletableFuture<QuestionReport> questionReport(ReadQuestionReportQuery query) {
        QuestionReportIdentifier reportId = query.reportId();
        return theme.questionReport(reportId).thenApply(report -> {
            if (report == null) {
                throw new QuestionReportProblems.QuestionReportNotFoundProblem(reportId.value());
            }
            return report;
        });
    }
}
