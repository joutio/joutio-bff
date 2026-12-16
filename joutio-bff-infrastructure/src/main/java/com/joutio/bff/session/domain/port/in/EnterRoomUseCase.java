package com.joutio.bff.session.domain.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Entrer dans une salle dont le canal de présence s'ouvre. */
@PrimaryPort
public interface EnterRoomUseCase {

    /** Compte la session dans la salle ; le joueur y entre à sa première session. */
    CompletableFuture<Void> enterRoom(SessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId);

    /** Réessaie l'entrée d'une session déjà comptée (salle pas encore projetée). */
    CompletableFuture<Void> retryEnterRoom(PlayerIdentifier playerId, RoomIdentifier roomId);

    /** Entrée refusée : la session ne compte plus, sans sortie à envoyer. */
    void abandonRoom(SessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId);
}
