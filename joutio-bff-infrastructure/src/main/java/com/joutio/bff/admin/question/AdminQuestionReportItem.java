package com.joutio.bff.admin.question;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.theme.domain.query.StaffQuestionReport;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Un signalement de la question, avec la carte de son signalant ({@code null} : compte supprimé). */
public record AdminQuestionReportItem(StaffQuestionReport report, @Nullable PlayerCard reporter) {

    public static AdminQuestionReportItem of(StaffQuestionReport report, Map<String, PlayerCard> players) {
        return new AdminQuestionReportItem(report, players.get(report.reporterId().value()));
    }
}
