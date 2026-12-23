package com.joutio.bff.report.application.aggregate;

import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.joutio.bff.report.TestReports.GAME;
import static com.joutio.bff.report.TestReports.PROFILE;
import static com.joutio.bff.report.TestReports.REPORTER;
import static com.joutio.bff.report.TestReports.TARGET;
import static com.joutio.bff.report.TestReports.game;
import static com.joutio.bff.report.TestReports.reportPlayer;
import static com.joutio.bff.report.TestReports.target;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Règles du signalement d'un joueur : autre que soi et que le compte système, au compte non supprimé, adversaire de la
 * partie éventuelle, terminée.
 */
class ReporterTest {

    private static final UserIdentifier STRANGER = new UserIdentifier("stranger");

    @Nested
    class ReportPlayer {

        @Test
        void a_report_from_the_profile_carries_no_game() {
            UserReportCommand.ReportUserCommand command = reporter(target(AccountStatus.ACTIVE))
                    .handle(reportPlayer(TARGET, null));

            assertThat(command.context()).isEqualTo(UserReportContext.PROFILE);
            assertThat(command.gameId()).isNull();
            assertThat(command.targetUserId()).isEqualTo(TARGET);
            assertThat(command.reporterId()).isEqualTo(REPORTER);
            assertThat(command.snapshot()).isEqualTo(PROFILE);
        }

        @Test
        void a_report_from_a_game_names_it() {
            UserReportCommand.ReportUserCommand command = reporter(target(AccountStatus.ACTIVE), game())
                    .handle(reportPlayer(TARGET, GAME));

            assertThat(command.context()).isEqualTo(UserReportContext.GAME);
            assertThat(command.gameId().value()).isEqualTo(GAME.value());
        }

        @Test
        void a_player_cannot_report_himself() {
            assertThatThrownBy(() -> reporter(target(AccountStatus.ACTIVE)).handle(reportPlayer(REPORTER, null)))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED));
        }

        @Test
        void the_system_account_is_protected() {
            UserIdentifier system = new UserIdentifier(JoutioConstants.SYSTEM_USER_ID);

            assertThatThrownBy(() -> reporter(target(AccountStatus.ACTIVE)).handle(reportPlayer(system, null)))
                    .is(problem(BffError.PROTECTED_ACCOUNT));
        }

        @Test
        void an_unknown_target_is_not_found() {
            assertThatThrownBy(() -> reporter().handle(reportPlayer(TARGET, null)))
                    .isInstanceOf(UserProblems.UserNotFoundProblem.class);
        }

        @Test
        void a_player_of_an_unknown_game_is_not_found() {
            assertThatThrownBy(() -> reporter(target(AccountStatus.ACTIVE)).handle(reportPlayer(TARGET, GAME)))
                    .isInstanceOf(GameProblems.GameNotFoundProblem.class);
        }

        @Test
        void a_deleted_target_is_refused() {
            assertThatThrownBy(() -> reporter(target(AccountStatus.DELETED)).handle(reportPlayer(TARGET, null)))
                    .is(problem(BffError.USER_REPORT_TARGET_DELETED));
        }

        @Test
        void a_game_in_progress_is_refused() {
            PlayedGame inProgress = game(GameStatus.IN_PROGRESS, Set.of(REPORTER, TARGET));

            assertThatThrownBy(() -> reportFrom(inProgress))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas terminée");
        }

        @Test
        void a_game_the_reporter_did_not_play_is_refused() {
            PlayedGame others = game(GameStatus.FINISHED, Set.of(TARGET, STRANGER));

            assertThatThrownBy(() -> reportFrom(others))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("Le joueur n'a pas participé");
        }

        @Test
        void a_game_the_target_did_not_play_is_refused() {
            PlayedGame others = game(GameStatus.FINISHED, Set.of(REPORTER, STRANGER));

            assertThatThrownBy(() -> reportFrom(others))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas l'adversaire");
        }

        private UserReportCommand.ReportUserCommand reportFrom(PlayedGame game) {
            return reporter(target(AccountStatus.ACTIVE), game).handle(reportPlayer(TARGET, GAME));
        }
    }

    private static Reporter reporter() {
        return reporter(new ReportTargets(List.of(), List.of()));
    }

    private static Reporter reporter(ReportedPlayer target) {
        return reporter(new ReportTargets(List.of(target), List.of()));
    }

    private static Reporter reporter(ReportedPlayer target, PlayedGame game) {
        return reporter(new ReportTargets(List.of(target), List.of(game)));
    }

    private static Reporter reporter(ReportTargets targets) {
        return Reporter.restore(REPORTER, targets);
    }
}
