package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Corps de {@code reject-question} : le motif, communiqué à l'auteur. */
public record RejectQuestionRequest(@NotBlank String questionId,
                                    @NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {

    public QuestionCommand.RejectQuestionCommand toCommand(Requester requester) {
        return new QuestionCommand.RejectQuestionCommand(
                new QuestionIdentifier(questionId),
                requester,
                new ModerationNote(reason),
                Instant.now());
    }
}
