package com.joutio.bff.report.domain.command;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.ReportComment;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Un joueur signale une question jouée dans une partie terminée, dans la langue qu'il a lue. */
@Command
public record ReportQuestionCommand(
        QuestionIdentifier questionId,
        GameIdentifier gameId,
        UserIdentifier reporterId,
        QuestionReportReasons reasons,
        @Nullable ReportComment comment,
        Language language) {
}
