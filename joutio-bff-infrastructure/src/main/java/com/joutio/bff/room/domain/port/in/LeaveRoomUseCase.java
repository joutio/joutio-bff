package com.joutio.bff.room.domain.port.in;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Faire sortir un joueur d'une salle (dernière session du joueur dans la salle partie). */
@PrimaryPort
public interface LeaveRoomUseCase {

    /** Envoie la sortie ; une salle purgée répond {@code 404}. */
    CompletableFuture<Void> leave(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason);
}
