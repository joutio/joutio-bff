package com.joutio.bff.report.domain.command;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportReasons;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Un joueur en signale un autre, depuis sa fiche ou depuis la partie qui les opposait ({@code gameId}). */
@Command
public record ReportPlayerCommand(
        UserIdentifier targetId,
        UserIdentifier reporterId,
        UserReportReasons reasons,
        @Nullable ReportComment comment,
        @Nullable GameIdentifier gameId) {
}
