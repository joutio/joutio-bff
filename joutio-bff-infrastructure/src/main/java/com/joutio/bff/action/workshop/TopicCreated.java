package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.identifier.TopicIdentifier;

/** Réponse de {@code POST /api/topics} : le sujet créé, nommé par le BFF. */
public record TopicCreated(String topicId) {

    public static TopicCreated of(TopicIdentifier topicId) {
        return new TopicCreated(topicId.value());
    }
}
