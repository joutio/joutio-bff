package com.joutio.bff.application;

import java.util.List;

/** Recherche globale : les ids des sujets et des joueurs trouvés, dans l'ordre de pertinence de leur propriétaire. */
public record Suggestions(List<String> topicIds, List<String> playerIds) {
}
