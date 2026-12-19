package com.joutio.bff.share.domain.model;

import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** La page de partage d'un sujet. */
public record ReadTopicSharePageQuery(TopicIdentifier topicId) implements ValueObject {
}
