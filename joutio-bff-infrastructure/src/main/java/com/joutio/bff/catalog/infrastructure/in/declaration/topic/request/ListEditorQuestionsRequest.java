package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.model.ListEditorQuestionsQuery;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code editor-questions} : le sujet dont l'atelier est lu. */
public record ListEditorQuestionsRequest(@NotBlank String topicId) {

    public ListEditorQuestionsQuery toQuery(SessionPlayer player) {
        return new ListEditorQuestionsQuery(player, new TopicIdentifier(topicId));
    }
}
