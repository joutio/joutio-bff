package com.joutio.bff.report.domain.command;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionReportReasons;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Les commandes du signalant : le joueur connecté signale une question ou un joueur, à l'instant où il le demande ; le
 * signalant les juge et rédige la commande du service propriétaire.
 */
public sealed interface ReporterCommand {

    UserIdentifier reporterId();

    Instant at();

    /** Signaler une question jouée dans une partie terminée, dans la langue qu'il a lue ({@code report-question}). */
    @Command
    record ReportQuestionCommand(UserIdentifier reporterId,
                                 QuestionIdentifier questionId,
                                 GameIdentifier gameId,
                                 QuestionReportReasons reasons,
                                 com.joutio.theme.domain.model.@Nullable ReportComment comment,
                                 Language language,
                                 Instant at) implements ReporterCommand {
    }

    /** Signaler un joueur, depuis sa fiche ou depuis une partie qui les opposait ({@code report-player}). */
    @Command
    record ReportPlayerCommand(UserIdentifier reporterId,
                               UserIdentifier targetId,
                               UserReportReasons reasons,
                               com.joutio.identity.domain.model.@Nullable ReportComment comment,
                               @Nullable GameIdentifier gameId,
                               Instant at) implements ReporterCommand {
    }
}
