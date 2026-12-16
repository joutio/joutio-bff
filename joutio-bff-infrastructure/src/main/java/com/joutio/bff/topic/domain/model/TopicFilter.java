package com.joutio.bff.topic.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Les filtres du catalogue publié pour un lecteur : le texte cherché, une catégorie, et ses seuls sujets suivis sur
 * demande.
 *
 * @param viewerId     le lecteur, dont les suivis restreignent le catalogue si {@code followedOnly}
 * @param text         le texte cherché, {@code null} ou vide pour aucun
 * @param category     la catégorie, {@code null} pour toutes
 * @param followedOnly seulement les sujets que le lecteur suit
 */
public record TopicFilter(PlayerIdentifier viewerId,
                          @Nullable String text,
                          @Nullable TopicCategory category,
                          boolean followedOnly) implements ValueObject {
}
