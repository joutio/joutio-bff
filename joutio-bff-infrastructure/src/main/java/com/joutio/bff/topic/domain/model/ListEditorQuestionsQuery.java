package com.joutio.bff.topic.domain.model;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Les questions de l'atelier d'un sujet ({@code editor-questions}), lues au nom de l'appelant. */
public record ListEditorQuestionsQuery(SessionPlayer player, TopicIdentifier topicId) implements ValueObject {

    public ListEditorQuestionsQuery {
        Objects.requireNonNull(player);
        Objects.requireNonNull(topicId);
    }
}
