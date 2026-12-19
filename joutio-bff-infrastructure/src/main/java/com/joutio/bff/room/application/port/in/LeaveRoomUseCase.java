package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.LeaveRoomCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Faire sortir un joueur d'une salle (dernier désabonnement du joueur au canal de la salle, ou session fermée). */
@PrimaryPort
public interface LeaveRoomUseCase {

    /** Envoie la sortie ; une salle purgée répond {@code 404}. */
    CompletableFuture<Void> leave(LeaveRoomCommand command);
}
