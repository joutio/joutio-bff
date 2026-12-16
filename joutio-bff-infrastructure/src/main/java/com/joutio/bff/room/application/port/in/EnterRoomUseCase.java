package com.joutio.bff.room.application.port.in;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Faire entrer un joueur dans une salle (présence constatée : premier abonnement du joueur au canal de la salle). */
@PrimaryPort
public interface EnterRoomUseCase {

    /**
     * Prépare et envoie l'entrée : salle jouable, aucun blocage dans un salon partagé, instantané du joueur. Une salle
     * encore inconnue est réessayée tant que le joueur reste sur son écran ; un refus est poussé au joueur. Le futur
     * se termine quand l'entrée est faite, refusée ou abandonnée, sans jamais échouer.
     */
    CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId);
}
