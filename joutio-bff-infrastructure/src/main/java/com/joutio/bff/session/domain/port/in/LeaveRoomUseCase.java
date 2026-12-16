package com.joutio.bff.session.domain.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Quitter une salle dont le canal de présence se ferme (écran quitté). */
@PrimaryPort
public interface LeaveRoomUseCase {

    /** La session ne compte plus dans la salle ; le joueur en sort ({@code LEFT}) à sa dernière session. */
    void leaveRoom(SessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId);
}
