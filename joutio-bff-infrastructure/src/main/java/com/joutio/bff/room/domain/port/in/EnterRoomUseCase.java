package com.joutio.bff.room.domain.port.in;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Faire entrer un joueur dans une salle (présence constatée : première session du joueur dans la salle). */
@PrimaryPort
public interface EnterRoomUseCase {

    /** Prépare et envoie l'entrée : salle jouable, aucun blocage dans un salon partagé, instantané du joueur. */
    CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId);
}
