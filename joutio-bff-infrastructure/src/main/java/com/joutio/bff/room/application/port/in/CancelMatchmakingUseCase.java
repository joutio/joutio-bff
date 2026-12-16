package com.joutio.bff.room.application.port.in;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Annuler la recherche d'adversaire d'un joueur (départ constaté de l'écran de recherche). */
@PrimaryPort
public interface CancelMatchmakingUseCase {

    /** Envoie l'annulation ; un ticket purgé répond {@code 404}. */
    CompletableFuture<Void> cancel(MatchmakingIdentifier ticketId,
                                   PlayerIdentifier playerId,
                                   MatchmakingCancelReason reason);
}
