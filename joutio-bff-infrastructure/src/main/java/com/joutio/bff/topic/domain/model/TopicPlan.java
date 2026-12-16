package com.joutio.bff.topic.domain.model;

import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicStatus;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Le plan qui plafonne un sujet : celui de son <b>créateur</b>, quel que soit l'auteur de la commande (son Premium,
 * ses sujets publiés, ce sujet compris s'il l'est).
 */
public record TopicPlan(TopicIdentifier topicId,
                        PlayerIdentifier creatorId,
                        TopicStatus status,
                        boolean creatorPremium,
                        long creatorPublishedTopics) implements ValueObject {

    /** Un sujet du compte système (seed) n'est pas plafonné. */
    public boolean exempt() {
        return JoutioConstants.SYSTEM_USER_ID.equals(creatorId.value());
    }

    public boolean published() {
        return status == TopicStatus.PUBLISHED;
    }

    /** Les autres sujets publiés du créateur, ce sujet exclu. */
    public long otherPublishedTopics() {
        if (published()) {
            return creatorPublishedTopics - 1;
        }
        return creatorPublishedTopics;
    }
}
