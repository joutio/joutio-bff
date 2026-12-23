package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/questions/{questionId}/rejection} : le motif, communiqué à l'auteur. */
public record RejectQuestionRequest(@NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {

    public QuestionCommand.RejectQuestionCommand toCommand(QuestionIdentifier questionId,
                                                           PlayerIdentifier requesterId) {
        return new QuestionCommand.RejectQuestionCommand(questionId, requesterId, new ModerationNote(reason));
    }
}
