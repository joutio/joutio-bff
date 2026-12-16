package com.joutio.bff.catalog.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

/**
 * Réponse de {@code POST /api/commands/<nom>}. L'effet d'une commande se lit dans les événements des ressources
 * qu'elle écrit, jamais dans sa réponse.
 *
 * @param id identifiant de l'agrégat créé par une commande de création ({@code create-room}, {@code create-topic}…),
 *           {@code null} sinon
 */
@QueryModel
public record CommandResult(@Nullable String id) {
}
