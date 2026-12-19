package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Le joueur entre dans une salle (premier abonnement du joueur au canal de la salle), à cet instant. */
@Command
public record EnterRoomCommand(RoomIdentifier roomId, PlayerIdentifier playerId, Instant enteredAt) {
}
