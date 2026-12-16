package com.joutio.bff.report.domain.query;

import com.joutio.theme.domain.query.QuestionReport;
import org.jmolecules.architecture.cqrs.QueryModel;

/** Le sujet et la question d'un signalement (lien d'une notification). */
@QueryModel
public record ReportLocation(String topicId, String questionId) {

    public static ReportLocation of(QuestionReport report) {
        return new ReportLocation(report.topicId().value(), report.questionId().value());
    }
}
