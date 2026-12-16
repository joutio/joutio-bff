package com.joutio.bff.presence.domain.port.in;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Entrer dans un salon dont le canal de présence s'ouvre. */
@PrimaryPort
public interface EnterRoomPresenceUseCase {

    /** Compte la session dans le salon ; le joueur y entre à sa première session. */
    CompletableFuture<Void> enterRoom(PresenceSessionIdentifier sessionId,
                                      PlayerIdentifier playerId,
                                      RoomIdentifier roomId);

    /** Réessaie l'entrée d'une session déjà comptée (salle pas encore projetée). */
    CompletableFuture<Void> retryEnterRoom(PlayerIdentifier playerId, RoomIdentifier roomId);

    /** Entrée refusée : la session ne compte plus, sans sortie à envoyer. */
    void abandonRoom(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId);
}
