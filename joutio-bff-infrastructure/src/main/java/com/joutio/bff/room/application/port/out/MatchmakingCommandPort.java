package com.joutio.bff.room.application.port.out;

import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Les commandes de présence envoyées à matchmaking (entrée, sortie, annulation d'un ticket). */
@SecondaryPort
public interface MatchmakingCommandPort {

    CompletableFuture<Void> enter(RoomCommand.EnterRoomCommand command);

    CompletableFuture<Void> leave(RoomCommand.LeaveRoomCommand command);

    CompletableFuture<Void> cancel(MatchmakingCommand.CancelMatchmakingCommand command);
}
