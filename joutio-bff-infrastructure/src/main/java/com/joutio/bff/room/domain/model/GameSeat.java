package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Une place dans une partie terminée : son joueur, et s'il est le bot. */
public record GameSeat(PlayerIdentifier playerId, boolean bot) implements ValueObject {
}
