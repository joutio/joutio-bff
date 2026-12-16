package com.joutio.bff.topic.domain.model;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Les questions de l'atelier d'un sujet ({@code editor-questions}), lues au nom de l'appelant. */
public record ListEditorQuestionsQuery(Caller caller, TopicIdentifier topicId) implements ValueObject {

    public ListEditorQuestionsQuery {
        Objects.requireNonNull(caller);
        Objects.requireNonNull(topicId);
    }
}
