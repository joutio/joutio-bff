package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Le joueur sort d'une salle (dernier désabonnement du joueur au canal de la salle, ou session fermée). */
@Command
public record LeaveRoomCommand(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason, Instant leftAt) {
}
