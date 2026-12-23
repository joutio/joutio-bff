package com.joutio.bff.action.report;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Corps de {@code POST /api/players/{playerId}/reports} : au moins un motif, une précision facultative, et
 * {@code gameId}, la partie où ce joueur a été affronté, quand le signalement part d'une partie.
 */
public record ReportPlayerRequest(@NotEmpty Set<UserReportReason> reasons,
                                  @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
                                  @Nullable String gameId) {

    public ReportPlayerCommand toCommand(SessionPlayer reporter, String playerId) {
        return new ReportPlayerCommand(
                reporter.userId(),
                new UserIdentifier(playerId),
                new UserReportReasons(reasons),
                OptionalTextRules.of(comment, ReportComment::new),
                OptionalTextRules.of(gameId, GameIdentifier::new));
    }
}
