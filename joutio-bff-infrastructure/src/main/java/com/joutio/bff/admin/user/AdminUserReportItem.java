package com.joutio.bff.admin.user;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.identity.domain.query.UserReport;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Un signalement reçu, avec la carte de son signalant ({@code null} : compte supprimé). */
public record AdminUserReportItem(UserReport report, @Nullable PlayerCard reporter) {

    public static AdminUserReportItem of(UserReport report, Map<String, PlayerCard> players) {
        return new AdminUserReportItem(report, players.get(report.reporterId().value()));
    }
}
