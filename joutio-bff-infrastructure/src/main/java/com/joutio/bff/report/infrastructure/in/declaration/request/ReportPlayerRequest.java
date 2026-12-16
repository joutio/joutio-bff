package com.joutio.bff.report.infrastructure.in.declaration.request;

import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/** Corps de {@code report-player} : au moins un motif ; {@code gameId}, la partie où l'adversaire a été joué. */
public record ReportPlayerRequest(@NotBlank String userId,
                                  @NotEmpty Set<UserReportReason> reasons,
                                  @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
                                  @Nullable String gameId) {

    public ReportPlayerCommand toCommand(SessionPlayer reporter) {
        return new ReportPlayerCommand(
                new UserIdentifier(userId),
                reporter.userId(),
                new UserReportReasons(reasons),
                OptionalTextRules.of(comment, ReportComment::new),
                OptionalTextRules.of(gameId, GameIdentifier::new));
    }
}
