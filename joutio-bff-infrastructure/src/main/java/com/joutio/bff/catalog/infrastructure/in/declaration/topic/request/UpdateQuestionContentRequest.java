package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code update-question-content} : le contenu d'une langue, ajouté ou remplacé en entier. */
public record UpdateQuestionContentRequest(@NotBlank String questionId, @NotNull @Valid QuestionContentInput content) {

    public QuestionCommand.UpdateQuestionContentCommand toCommand(Requester requester) {
        return new QuestionCommand.UpdateQuestionContentCommand(
                new QuestionIdentifier(questionId),
                requester,
                content.toContent(),
                Instant.now());
    }
}
