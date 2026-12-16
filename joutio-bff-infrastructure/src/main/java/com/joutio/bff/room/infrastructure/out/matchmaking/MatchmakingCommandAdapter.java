package com.joutio.bff.room.infrastructure.out.matchmaking;

import com.joutio.bff.room.domain.port.out.MatchmakingCommandPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Les commandes de présence par le bus de commandes de matchmaking. */
@Component
@SecondaryAdapter
public class MatchmakingCommandAdapter implements MatchmakingCommandPort {

    private final CommandGateway commandGateway;

    public MatchmakingCommandAdapter(CommandGateway commandGateway) {
        this.commandGateway = commandGateway;
    }

    @Override
    public CompletableFuture<Void> enter(RoomCommand.EnterRoomCommand command) {
        return commandGateway.send(command).thenAccept(_ -> {
        });
    }

    @Override
    public CompletableFuture<Void> leave(RoomCommand.LeaveRoomCommand command) {
        return commandGateway.send(command).thenAccept(_ -> {
        });
    }

    @Override
    public CompletableFuture<Void> cancel(MatchmakingCommand.CancelMatchmakingCommand command) {
        return commandGateway.send(command).thenAccept(_ -> {
        });
    }
}
