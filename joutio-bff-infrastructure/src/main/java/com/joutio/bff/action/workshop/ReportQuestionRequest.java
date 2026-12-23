package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.GameIdentifier;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.ReportComment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code POST /api/questions/{questionId}/reports}, depuis la revue d'une partie : au moins un motif, la
 * partie où la question a été jouée et la langue lue. Theme juge que le signalant l'a jouée dans cette partie terminée.
 */
public record ReportQuestionRequest(@NotBlank @Size(max = 255) String gameId,
                                    @NotEmpty Set<QuestionReportReason> reasons,
                                    @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
                                    @NotNull Language language) {

    public QuestionReportCommand.ReportQuestionCommand toCommand(QuestionIdentifier questionId,
                                                                 PlayerIdentifier reporterId) {
        return new QuestionReportCommand.ReportQuestionCommand(
                QuestionReportThreadIdentifier.of(questionId),
                questionId,
                reporterId,
                new GameIdentifier(gameId),
                new QuestionReportReasons(reasons),
                OptionalTextRules.of(comment, ReportComment::new),
                language);
    }
}
