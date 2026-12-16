package com.joutio.bff.topic.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/** Recherche globale : les ids des sujets et des joueurs trouvés, dans l'ordre de pertinence de leur propriétaire. */
@QueryModel
public record Suggestions(List<String> topicIds, List<String> playerIds) {
}
