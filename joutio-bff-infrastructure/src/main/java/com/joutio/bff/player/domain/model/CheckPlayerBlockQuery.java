package com.joutio.bff.player.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Deux joueurs dont on vérifie qu'aucun n'a bloqué l'autre. */
public record CheckPlayerBlockQuery(PlayerIdentifier playerId, PlayerIdentifier otherId) implements ValueObject {
}
