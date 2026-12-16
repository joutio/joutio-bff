package com.joutio.bff.report.application.service;

import com.joutio.bff.report.FakeReporterPort;
import com.joutio.bff.report.domain.model.LocateQuestionReportQuery;
import com.joutio.bff.report.domain.query.ReportLocation;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.exception.QuestionProblems;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.report.TestReports.GAME;
import static com.joutio.bff.report.TestReports.QUESTION;
import static com.joutio.bff.report.TestReports.REPORTER;
import static com.joutio.bff.report.TestReports.TOPIC;
import static com.joutio.bff.report.TestReports.game;
import static com.joutio.bff.report.TestReports.question;
import static com.joutio.bff.report.TestReports.reportQuestion;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** {@code report-question} sur un faux port (question et partie lues, {@code 404} sinon) et l'emplacement d'un signalement. */
class QuestionReportServiceTest {

    private static final QuestionReportIdentifier REPORT = new QuestionReportIdentifier("report-1");

    private final FakeReporterPort reporters = new FakeReporterPort();
    private QuestionReport located;
    private final QuestionReportService service = new QuestionReportService(
            reporters,
            reportId -> CompletableFuture.completedFuture(located));

    @Test
    void a_played_question_is_reported() {
        reporters.questions.put(QUESTION, question());
        reporters.games.put(GAME, game());

        QuestionReportCommand.ReportQuestionCommand command = service.report(reportQuestion()).join();

        assertThat(command.questionId()).isEqualTo(QUESTION);
        assertThat(command.reporterId().value()).isEqualTo(REPORTER.value());
    }

    @Test
    void an_unknown_question_is_not_found() {
        reporters.games.put(GAME, game());

        assertThatThrownBy(() -> service.report(reportQuestion()).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(QuestionProblems.QuestionNotFoundProblem.class);
    }

    @Test
    void an_unknown_game_is_not_found() {
        reporters.questions.put(QUESTION, question());

        assertThatThrownBy(() -> service.report(reportQuestion()).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(GameProblems.GameNotFoundProblem.class);
    }

    @Test
    void the_aggregate_refusal_reaches_the_caller() {
        reporters.questions.put(QUESTION, question());
        reporters.games.put(GAME, game(GameStatus.IN_PROGRESS, Set.of(REPORTER), TOPIC));

        assertThatThrownBy(() -> service.report(reportQuestion()).join())
                .cause()
                .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED));
    }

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
