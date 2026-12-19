package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Ouvrir une salle contre le bot ({@code create-bot-room}). */
@PrimaryPort
public interface CreateBotRoomUseCase {

    /** Sujet jouable et quota des salons bot respecté. */
    CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateBotRoomCommand command);
}
