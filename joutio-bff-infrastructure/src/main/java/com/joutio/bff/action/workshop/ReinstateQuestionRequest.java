package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Corps de {@code PUT /api/questions/{questionId}/reinstatement} : une note facultative. */
public record ReinstateQuestionRequest(@Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionCommand.ReinstateQuestionCommand toCommand(QuestionIdentifier questionId,
                                                              PlayerIdentifier requesterId) {
        return new QuestionCommand.ReinstateQuestionCommand(questionId, requesterId,
                OptionalTextRules.of(note, ModerationNote::new));
    }
}
