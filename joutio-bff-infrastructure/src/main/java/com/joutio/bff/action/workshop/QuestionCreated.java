package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.identifier.QuestionIdentifier;

/** Réponse de {@code POST /api/topics/{topicId}/questions} : la question créée, nommée par le BFF. */
public record QuestionCreated(String questionId) {

    public static QuestionCreated of(QuestionIdentifier questionId) {
        return new QuestionCreated(questionId.value());
    }
}
