package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.TeamQuestionReport;

import java.util.List;

/** Une question signalée dans la file de modération : énoncé, suspension, signalements ouverts et leurs motifs. */
public record ReportedQuestionItem(String questionId,
                                   String text,
                                   boolean suspended,
                                   int openReports,
                                   List<ReasonCountItem> reasons) {

    public static ReportedQuestionItem of(ReportedQuestion reported, Language language) {
        EditorQuestion question = reported.question();
        List<TeamQuestionReport> open = reported.thread().reports().stream()
                .filter(report -> report.status() == QuestionReportStatus.OPEN)
                .toList();
        return new ReportedQuestionItem(
                question.questionId().value(),
                WorkshopQuestionView.textOf(question.contents(), language),
                question.status() == QuestionStatus.SUSPENDED,
                open.size(),
                ReasonCountItem.of(open));
    }
}
