package com.joutio.bff.report.domain.command;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ReportComment;
import com.joutio.identity.domain.model.UserReportReasons;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/**
 * Le joueur connecté signale un joueur, depuis sa fiche ou depuis une partie qui les opposait ; le signalant la juge et
 * rédige la commande d'identity, qu'identity date.
 */
@Command
public record ReportPlayerCommand(UserIdentifier reporterId,
                                  UserIdentifier targetId,
                                  UserReportReasons reasons,
                                  @Nullable ReportComment comment,
                                  @Nullable GameIdentifier gameId) {
}
