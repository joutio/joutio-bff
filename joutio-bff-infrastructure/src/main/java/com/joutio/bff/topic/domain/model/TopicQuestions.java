package com.joutio.bff.topic.domain.model;

import com.joutio.theme.domain.model.QuestionStatus;
import org.jmolecules.ddd.types.ValueObject;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Les questions d'un sujet, par statut. Comptent dans le plafond les questions en attente, approuvées ou suspendues ;
 * ni les archivées ni les rejetées.
 */
public record TopicQuestions(List<QuestionStatus> statuses) implements ValueObject {

    private static final Set<QuestionStatus> COUNTED =
            EnumSet.of(QuestionStatus.PENDING, QuestionStatus.APPROVED, QuestionStatus.SUSPENDED);

    public TopicQuestions {
        statuses = List.copyOf(statuses);
    }

    /** Aucune question (sujet inconnu). */
    public static TopicQuestions none() {
        return new TopicQuestions(List.of());
    }

    /** Les questions qui occupent une place dans le plafond du sujet. */
    public int counted() {
        return (int) statuses.stream()
                .filter(COUNTED::contains)
                .count();
    }
}
