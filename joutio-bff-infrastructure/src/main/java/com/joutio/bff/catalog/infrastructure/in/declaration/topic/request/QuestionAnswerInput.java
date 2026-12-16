package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.QuestionAnswerDraft;
import com.joutio.theme.domain.model.QuestionChoice;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Une des quatre réponses d'un contenu de question : son choix (A-D) et son texte ; une partie d'un corps. */
public record QuestionAnswerInput(
        @NotNull QuestionChoice choice,
        @NotBlank String text
) {

    public QuestionAnswerDraft toDraft() {
        return new QuestionAnswerDraft(choice, text);
    }
}
