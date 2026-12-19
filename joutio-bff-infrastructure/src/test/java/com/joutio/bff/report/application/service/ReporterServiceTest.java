package com.joutio.bff.report.application.service;

import com.joutio.bff.report.FakeReporterPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.theme.domain.command.QuestionReportCommand;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.joutio.bff.report.TestReports.GAME;
import static com.joutio.bff.report.TestReports.NOW;
import static com.joutio.bff.report.TestReports.QUESTION;
import static com.joutio.bff.report.TestReports.REPORTER;
import static com.joutio.bff.report.TestReports.TARGET;
import static com.joutio.bff.report.TestReports.TOPIC;
import static com.joutio.bff.report.TestReports.game;
import static com.joutio.bff.report.TestReports.question;
import static com.joutio.bff.report.TestReports.reportPlayer;
import static com.joutio.bff.report.TestReports.reportQuestion;
import static com.joutio.bff.report.TestReports.target;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code report-question} et {@code report-player} sur un faux port : le signalant chargé pour la commande la juge et
 * rend la commande du service propriétaire ; ses refus atteignent l'appelant.
 */
class ReporterServiceTest {

    private final FakeReporterPort reporters = new FakeReporterPort();
    private final ReporterService service = new ReporterService(reporters);

    @Test
    void a_played_question_is_reported_at_the_instant_of_the_command() {
        reporters.questions.put(QUESTION, question());
        reporters.games.put(GAME, game());

        QuestionReportCommand.ReportQuestionCommand command = service.report(reportQuestion()).join();

        assertThat(command.questionId()).isEqualTo(QUESTION);
        assertThat(command.reporterId().value()).isEqualTo(REPORTER.value());
        assertThat(command.reportedAt()).isEqualTo(NOW);
    }

    @Test
    void the_refusal_of_a_question_report_reaches_the_caller() {
        reporters.questions.put(QUESTION, question());
        reporters.games.put(GAME, game(GameStatus.IN_PROGRESS, Set.of(REPORTER), TOPIC));

        assertThatThrownBy(() -> service.report(reportQuestion()).join())
                .cause()
                .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED));
    }

    @Test
    void a_player_is_reported_from_a_game() {
        reporters.players.put(TARGET, target(AccountStatus.ACTIVE));
        reporters.games.put(GAME, game());

        UserReportCommand.ReportUserCommand report = service.report(reportPlayer(TARGET, GAME)).join();

        assertThat(report.context()).isEqualTo(UserReportContext.GAME);
        assertThat(report.reporterId()).isEqualTo(REPORTER);
        assertThat(report.reportedAt()).isEqualTo(NOW);
    }

    @Test
    void the_refusal_of_a_player_report_reaches_the_caller() {
        assertThatThrownBy(() -> service.report(reportPlayer(REPORTER, null)).join())
                .cause()
                .is(problem(BffError.USER_REPORT_NOT_ALLOWED));
    }
}
