package com.joutio.bff.report.infrastructure.in.declaration;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.report.infrastructure.in.declaration.request.ReportPlayerRequest;
import com.joutio.bff.report.infrastructure.in.declaration.request.ReportQuestionRequest;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.QuestionReportReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Les corps du catalogue deviennent des commandes typées ; un texte vide vaut absence. */
class ReportCatalogTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void a_blank_comment_and_game_are_absent() {
        ReportPlayerRequest request = new ReportPlayerRequest("target",
                Set.of(UserReportReason.values()[0]),
                " ",
                "");

        ReportPlayerCommand command = request.toCommand(TestSessions.player("reporter"), AT);

        assertThat(command.targetId()).isEqualTo(new UserIdentifier("target"));
        assertThat(command.reporterId()).isEqualTo(new UserIdentifier("reporter"));
        assertThat(command.comment()).isNull();
        assertThat(command.gameId()).isNull();
        assertThat(command.at()).isEqualTo(AT);
    }

    @Test
    void a_question_report_names_its_reporter() {
        ReportQuestionRequest request = new ReportQuestionRequest("question-1",
                "game-1",
                Set.of(QuestionReportReason.values()[0]),
                "Réponse fausse",
                Language.values()[0]);

        ReportQuestionCommand command = request.toCommand(TestSessions.player("reporter"), AT);

        assertThat(command.reporterId()).isEqualTo(new UserIdentifier("reporter"));
        assertThat(command.gameId().value()).isEqualTo("game-1");
        assertThat(command.comment()).isNotNull();
    }
}
