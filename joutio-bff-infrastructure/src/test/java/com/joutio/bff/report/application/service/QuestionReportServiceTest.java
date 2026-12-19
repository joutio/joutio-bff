package com.joutio.bff.report.application.service;

import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.bff.report.domain.query.ReportLocation;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.report.TestReports.question;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** L'emplacement d'un signalement de question lu chez theme, {@code 404} s'il est inconnu. */
class QuestionReportServiceTest {

    private static final QuestionReportIdentifier REPORT = new QuestionReportIdentifier("report-1");

    private QuestionReport located;
    private final QuestionReportService service =
            new QuestionReportService(reportId -> CompletableFuture.completedFuture(located));

    @Test
    void a_report_is_located_by_its_topic_and_question() {
        located = mock(QuestionReport.class);
        when(located.topicId()).thenReturn(new TopicIdentifier("topic-1"));
        when(located.questionId()).thenReturn(new QuestionIdentifier("question-1"));

        assertThat(service.locate(new LocateQuestionReportQuery(REPORT)).join()).isEqualTo(new ReportLocation("topic-1", "question-1"));
    }

    @Test
    void an_unknown_report_is_not_found() {
        assertThatThrownBy(() -> service.locate(new LocateQuestionReportQuery(REPORT)).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(QuestionReportProblems.QuestionReportNotFoundProblem.class);
    }
}
