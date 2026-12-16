package com.joutio.bff.report.application.service;

import com.joutio.bff.report.FakeReporterPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportContext;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletionException;

import static com.joutio.bff.report.TestReports.GAME;
import static com.joutio.bff.report.TestReports.REPORTER;
import static com.joutio.bff.report.TestReports.TARGET;
import static com.joutio.bff.report.TestReports.game;
import static com.joutio.bff.report.TestReports.reportPlayer;
import static com.joutio.bff.report.TestReports.target;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@code report-player} sur un faux port : refus avant toute lecture, {@code 404} d'un compte ou d'une partie inconnus. */
class UserReportServiceTest {

    private final FakeReporterPort reporters = new FakeReporterPort();
    private final UserReportService service = new UserReportService(reporters);

    @Test
    void a_player_cannot_report_himself_and_nothing_is_read() {
        assertThatThrownBy(() -> service.report(reportPlayer(REPORTER, null)))
                .isInstanceOfSatisfying(BffProblem.class,
                        problem -> assertThat(problem.error()).isEqualTo(BffError.USER_REPORT_NOT_ALLOWED));
        assertThat(reporters.reads).isEmpty();
    }

    @Test
    void an_unknown_target_is_not_found() {
        assertThatThrownBy(() -> service.report(reportPlayer(TARGET, null)).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(UserProblems.UserNotFoundProblem.class);
    }

    @Test
    void an_unknown_game_is_not_found() {
        reporters.players.put(TARGET, target(AccountStatus.ACTIVE));

        assertThatThrownBy(() -> service.report(reportPlayer(TARGET, GAME)).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(GameProblems.GameNotFoundProblem.class);
    }

    @Test
    void a_report_from_the_profile_carries_no_game() {
        reporters.players.put(TARGET, target(AccountStatus.ACTIVE));

        UserReportCommand.ReportUserCommand report = service.report(reportPlayer(TARGET, null)).join();

        assertThat(report.context()).isEqualTo(UserReportContext.PROFILE);
        assertThat(report.gameId()).isNull();
        assertThat(report.reporterId()).isEqualTo(REPORTER);
        assertThat(reporters.reads).containsExactly(TARGET);
    }

    @Test
    void a_report_from_a_game_names_it() {
        reporters.players.put(TARGET, target(AccountStatus.ACTIVE));
        reporters.games.put(GAME, game());

        UserReportCommand.ReportUserCommand report = service.report(reportPlayer(TARGET, GAME)).join();

        assertThat(report.context()).isEqualTo(UserReportContext.GAME);
    }
}
