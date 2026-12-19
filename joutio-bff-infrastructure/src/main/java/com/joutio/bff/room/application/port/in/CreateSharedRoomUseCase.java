package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Ouvrir un salon partagé par lien ({@code create-room}). */
@PrimaryPort
public interface CreateSharedRoomUseCase {

    /** Sujet jouable, un seul salon par sujet et quota des salons respecté. */
    CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateSharedRoomCommand command);
}
