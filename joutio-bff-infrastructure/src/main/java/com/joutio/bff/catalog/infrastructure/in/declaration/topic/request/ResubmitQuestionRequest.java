package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code resubmit-question}. */
public record ResubmitQuestionRequest(@NotBlank String questionId) {

    public QuestionCommand.ResubmitQuestionCommand toCommand(Requester requester) {
        return new QuestionCommand.ResubmitQuestionCommand(
                new QuestionIdentifier(questionId),
                requester,
                Instant.now());
    }
}
