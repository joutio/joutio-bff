package com.joutio.bff.presence.domain.port.in;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Quitter un salon dont le canal de présence se ferme (écran quitté). */
@PrimaryPort
public interface LeaveRoomPresenceUseCase {

    /** La session ne compte plus dans le salon ; le joueur en sort ({@code LEFT}) à sa dernière session. */
    void leaveRoom(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId);
}
