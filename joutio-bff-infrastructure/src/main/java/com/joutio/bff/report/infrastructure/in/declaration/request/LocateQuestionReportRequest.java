package com.joutio.bff.report.infrastructure.in.declaration.request;

import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code question-report-location} : le signalement à situer. */
public record LocateQuestionReportRequest(@NotBlank String reportId) {

    public LocateQuestionReportQuery toQuery() {
        return new LocateQuestionReportQuery(new QuestionReportIdentifier(reportId));
    }
}
