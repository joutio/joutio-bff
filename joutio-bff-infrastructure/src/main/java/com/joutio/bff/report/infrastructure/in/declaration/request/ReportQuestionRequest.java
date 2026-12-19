package com.joutio.bff.report.infrastructure.in.declaration.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.ReportComment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/** Corps de {@code report-question} : au moins un motif, la partie où la question a été jouée et la langue lue. */
public record ReportQuestionRequest(@NotBlank String questionId,
                                    @NotBlank String gameId,
                                    @NotEmpty Set<QuestionReportReason> reasons,
                                    @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
                                    @NotNull Language language) {

    public ReportQuestionCommand toCommand(SessionPlayer reporter, Instant at) {
        return new ReportQuestionCommand(
                reporter.userId(),
                new QuestionIdentifier(questionId),
                new GameIdentifier(gameId),
                new QuestionReportReasons(reasons),
                OptionalTextRules.of(comment, ReportComment::new),
                language,
                at);
    }
}
