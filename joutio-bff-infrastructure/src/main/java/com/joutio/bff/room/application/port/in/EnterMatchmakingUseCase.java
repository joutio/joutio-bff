package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Chercher un adversaire sur un sujet ({@code enter-matchmaking}). */
@PrimaryPort
public interface EnterMatchmakingUseCase {

    /** Prépare le ticket : Elo et langue du joueur, couverture du sujet, joueurs en relation de blocage. */
    CompletableFuture<MatchmakingCommand.StartMatchmakingCommand> enter(EnterMatchmakingCommand command);
}
