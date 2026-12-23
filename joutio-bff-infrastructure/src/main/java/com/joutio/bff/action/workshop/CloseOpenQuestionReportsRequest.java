package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionReportOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PUT /api/questions/{questionId}/reports/closure} : clore tous les signalements ouverts de la
 * question, {@code RESOLVED} (question corrigée) ou {@code DISMISSED} (écartés), avec une note facultative.
 */
public record CloseOpenQuestionReportsRequest(@NotNull QuestionReportOutcome outcome,
                                              @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionReportCommand.CloseOpenQuestionReportsCommand toCommand(QuestionIdentifier questionId,
                                                                           PlayerIdentifier requesterId) {
        return new QuestionReportCommand.CloseOpenQuestionReportsCommand(
                QuestionReportThreadIdentifier.of(questionId),
                requesterId,
                outcome,
                OptionalTextRules.of(note, ModerationNote::new));
    }
}
