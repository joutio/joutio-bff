package com.joutio.bff.action.report;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.UserReportReason;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Le corps d'un signalement de joueur vise le joueur du chemin ; un texte vide vaut absence. */
class ReportPlayerRequestTest {

    @Test
    void the_report_targets_the_player_of_the_path() {
        ReportPlayerRequest request = new ReportPlayerRequest(Set.of(UserReportReason.values()[0]), " ", "");

        ReportPlayerCommand command = request.toCommand(TestSessions.player("reporter"), "target");

        assertThat(command.targetId()).isEqualTo(new UserIdentifier("target"));
        assertThat(command.reporterId()).isEqualTo(new UserIdentifier("reporter"));
        assertThat(command.comment()).isNull();
        assertThat(command.gameId()).isNull();
    }
}
