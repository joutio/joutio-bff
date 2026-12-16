package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.query.QuestionQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code admin-question} : la question détaillée pour le staff. */
public record GetStaffQuestionDetailRequest(@NotBlank String questionId) {

    public QuestionQuery.GetStaffQuestionDetailQuery toQuery() {
        return new QuestionQuery.GetStaffQuestionDetailQuery(new QuestionIdentifier(questionId));
    }
}
