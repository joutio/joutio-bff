package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import org.jmolecules.ddd.types.ValueObject;

/** Les questions approuvées d'un sujet par combinaison de langues, que porte le ticket d'une recherche. */
public record TopicCoverage(TopicIdentifier topicId, TopicLanguageCoverage coverage) implements ValueObject {
}
