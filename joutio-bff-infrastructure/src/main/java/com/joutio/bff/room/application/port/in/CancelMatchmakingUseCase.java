package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.CancelMatchmakingCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Arrêter la recherche d'un joueur, par départ constaté. */
@PrimaryPort
public interface CancelMatchmakingUseCase {

    /** Envoie l'annulation ; un ticket purgé répond {@code 404}. */
    CompletableFuture<Void> cancel(CancelMatchmakingCommand command);
}
