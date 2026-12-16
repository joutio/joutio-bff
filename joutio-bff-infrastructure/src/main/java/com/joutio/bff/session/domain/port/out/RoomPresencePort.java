package com.joutio.bff.session.domain.port.out;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * La présence du joueur dans une salle chez matchmaking : entrée à sa première session dans la salle, sortie à sa
 * dernière. Fourni par le contexte room, qui prépare l'entrée.
 */
@SecondaryPort
public interface RoomPresencePort {

    /** Le joueur entre ; un refus (salle pleine, sujet indisponible, salle absente) échoue le futur. */
    CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId);

    /** Le joueur sort ; une salle purgée échoue le futur. */
    CompletableFuture<Void> leave(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason);
}
