package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Le sujet d'un nouveau départ (salle, défi, appariement) et son statut chez theme ({@code null} : sujet inconnu). */
public record PlayableTopic(TopicIdentifier topicId, @Nullable TopicStatus status) implements ValueObject {

    /** Seul un sujet publié se joue. */
    public boolean playable() {
        return status == TopicStatus.PUBLISHED;
    }

    /** Refuse un sujet inconnu ou non publié ({@code TopicUnavailableProblem} de theme). */
    public void requirePlayable() {
        if (!playable()) {
            throw new TopicProblems.TopicUnavailableProblem(topicId.value());
        }
    }
}
