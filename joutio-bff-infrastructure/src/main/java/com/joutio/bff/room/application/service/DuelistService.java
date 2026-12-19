package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.aggregate.Duelist;
import com.joutio.bff.room.application.port.in.CreateBotRoomUseCase;
import com.joutio.bff.room.application.port.in.CreateChallengeUseCase;
import com.joutio.bff.room.application.port.in.CreateSharedRoomUseCase;
import com.joutio.bff.room.application.port.in.EnterMatchmakingUseCase;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Le duelliste : chaque commande ({@code create-challenge}, {@code create-room}, {@code create-bot-room},
 * {@code enter-matchmaking}) charge le {@link Duelist} pour elle, le fait juger, et rend la commande de matchmaking
 * qu'il a rédigée, que le catalogue envoie.
 */
@Service
public class DuelistService implements CreateChallengeUseCase,
        CreateSharedRoomUseCase,
        CreateBotRoomUseCase,
        EnterMatchmakingUseCase {

    private final DuelistPort duelists;

    public DuelistService(DuelistPort duelists) {
        this.duelists = duelists;
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> challenge(CreateChallengeCommand command) {
        return duelists.duelist(command).thenApply(duelist -> duelist.handle(command));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateSharedRoomCommand command) {
        return duelists.duelist(command).thenApply(duelist -> duelist.handle(command));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateBotRoomCommand command) {
        return duelists.duelist(command).thenApply(duelist -> duelist.handle(command));
    }

    @Override
    public CompletableFuture<MatchmakingCommand.StartMatchmakingCommand> enter(EnterMatchmakingCommand command) {
        return duelists.duelist(command).thenApply(duelist -> duelist.handle(command));
    }
}
