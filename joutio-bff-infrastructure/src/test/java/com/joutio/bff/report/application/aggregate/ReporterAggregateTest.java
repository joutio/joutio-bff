package com.joutio.bff.report.application.aggregate;

import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.bff.report.domain.model.ReporterSnapshot;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static com.joutio.bff.report.TestReports.GAME;
import static com.joutio.bff.report.TestReports.PLAYED;
import static com.joutio.bff.report.TestReports.PROFILE;
import static com.joutio.bff.report.TestReports.QUESTION;
import static com.joutio.bff.report.TestReports.REPORTER;
import static com.joutio.bff.report.TestReports.TARGET;
import static com.joutio.bff.report.TestReports.TOPIC;
import static com.joutio.bff.report.TestReports.TOPIC_CREATOR;
import static com.joutio.bff.report.TestReports.game;
import static com.joutio.bff.report.TestReports.question;
import static com.joutio.bff.report.TestReports.reportPlayer;
import static com.joutio.bff.report.TestReports.reportQuestion;
import static com.joutio.bff.report.TestReports.target;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Règles d'un signalement : une question jouée par le signalant dans une partie terminée de son sujet ; un joueur
 * autre que soi et que le compte système, au compte non supprimé, adversaire de la partie éventuelle, terminée.
 */
class ReporterAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final UserIdentifier STRANGER = new UserIdentifier("stranger");

    @Nested
    class ReportQuestion {

        @Test
        void a_played_question_is_reported_as_it_was_played() {
            QuestionReportCommand.ReportQuestionCommand command = reporter().reportQuestion(
                    reportQuestion(), question(), game(), NOW);

            assertThat(command.questionId()).isEqualTo(QUESTION);
            assertThat(command.topicId()).isEqualTo(TOPIC);
            assertThat(command.topicCreatorId()).isEqualTo(TOPIC_CREATOR);
            assertThat(command.reporterId()).isEqualTo(new PlayerIdentifier(REPORTER.value()));
            assertThat(command.gameId().value()).isEqualTo(GAME.value());
            assertThat(command.threadId().value()).isNotBlank();
            assertThat(command.snapshot()).isEqualTo(PLAYED);
            assertThat(command.reportedAt()).isEqualTo(NOW);
        }

        @Test
        void a_game_in_progress_is_refused() {
            PlayedGame inProgress = game(GameStatus.IN_PROGRESS, Set.of(REPORTER, TARGET), TOPIC);

            assertThatThrownBy(() -> reporter().reportQuestion(reportQuestion(), question(), inProgress, NOW))
                    .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas terminée");
        }

        @Test
        void a_game_the_reporter_did_not_play_is_refused() {
            PlayedGame others = game(GameStatus.FINISHED, Set.of(TARGET, STRANGER), TOPIC);

            assertThatThrownBy(() -> reporter().reportQuestion(reportQuestion(), question(), others, NOW))
                    .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas participé");
        }

        @Test
        void a_question_not_played_in_the_game_is_refused() {
            ReportedQuestion unplayed = new ReportedQuestion(new QuestionIdentifier("question-2"), TOPIC, null);

            assertThatThrownBy(() -> reporter().reportQuestion(reportQuestion(), unplayed, game(), NOW))
                    .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas été jouée");
        }

        @Test
        void a_question_of_another_topic_is_refused() {
            PlayedGame otherTopic = game(GameStatus.FINISHED, Set.of(REPORTER, TARGET), new TopicIdentifier("topic-2"));

            assertThatThrownBy(() -> reporter().reportQuestion(reportQuestion(), question(), otherTopic, NOW))
                    .is(problem(BffError.QUESTION_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas été jouée");
        }
    }

    @Nested
    class ReportPlayer {

        @Test
        void a_report_from_the_profile_carries_no_game() {
            UserReportCommand.ReportUserCommand command = reporter().reportPlayer(
                    reportPlayer(TARGET, null), target(AccountStatus.ACTIVE), Optional.empty(), NOW);

            assertThat(command.context()).isEqualTo(UserReportContext.PROFILE);
            assertThat(command.gameId()).isNull();
            assertThat(command.targetUserId()).isEqualTo(TARGET);
            assertThat(command.reporterId()).isEqualTo(REPORTER);
            assertThat(command.snapshot()).isEqualTo(PROFILE);
            assertThat(command.reportedAt()).isEqualTo(NOW);
        }

        @Test
        void a_report_from_a_game_names_it() {
            UserReportCommand.ReportUserCommand command = reporter().reportPlayer(
                    reportPlayer(TARGET, GAME), target(AccountStatus.ACTIVE), Optional.of(game()), NOW);

            assertThat(command.context()).isEqualTo(UserReportContext.GAME);
            assertThat(command.gameId().value()).isEqualTo(GAME.value());
        }

        @Test
        void a_player_cannot_report_himself() {
            assertThatThrownBy(() -> reporter().requireReportable(REPORTER))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED));
        }

        @Test
        void the_system_account_is_protected() {
            assertThatThrownBy(() -> reporter().requireReportable(new UserIdentifier(JoutioConstants.SYSTEM_USER_ID)))
                    .is(problem(BffError.PROTECTED_ACCOUNT));
        }

        @Test
        void another_player_is_reportable() {
            assertThatCode(() -> reporter().requireReportable(TARGET)).doesNotThrowAnyException();
        }

        @Test
        void a_deleted_target_is_refused() {
            assertThatThrownBy(() -> reporter().reportPlayer(
                    reportPlayer(TARGET, null), target(AccountStatus.DELETED), Optional.empty(), NOW))
                    .is(problem(BffError.USER_REPORT_TARGET_DELETED));
        }

        @Test
        void a_game_in_progress_is_refused() {
            PlayedGame inProgress = game(GameStatus.IN_PROGRESS, Set.of(REPORTER, TARGET), TOPIC);

            assertThatThrownBy(() -> reportFrom(inProgress))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas terminée");
        }

        @Test
        void a_game_the_reporter_did_not_play_is_refused() {
            PlayedGame others = game(GameStatus.FINISHED, Set.of(TARGET, STRANGER), TOPIC);

            assertThatThrownBy(() -> reportFrom(others))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("Le joueur n'a pas participé");
        }

        @Test
        void a_game_the_target_did_not_play_is_refused() {
            PlayedGame others = game(GameStatus.FINISHED, Set.of(REPORTER, STRANGER), TOPIC);

            assertThatThrownBy(() -> reportFrom(others))
                    .is(problem(BffError.USER_REPORT_NOT_ALLOWED))
                    .hasMessageContaining("pas l'adversaire");
        }

        private UserReportCommand.ReportUserCommand reportFrom(PlayedGame game) {
            return reporter().reportPlayer(reportPlayer(TARGET, GAME), target(AccountStatus.ACTIVE), Optional.of(game), NOW);
        }
    }

    private static ReporterAggregate reporter() {
        return ReporterAggregate.from(new ReporterSnapshot(REPORTER));
    }
}
