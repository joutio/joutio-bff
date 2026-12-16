package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.aggregate.Duelist;
import com.joutio.bff.room.application.port.in.CreateBotRoomUseCase;
import com.joutio.bff.room.application.port.in.CreateChallengeUseCase;
import com.joutio.bff.room.application.port.in.CreateSharedRoomUseCase;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.domain.command.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Salles : préparation des commandes de création du catalogue ({@code create-challenge}, {@code create-room},
 * {@code create-bot-room}). Une création lit en parallèle le duelliste et ce qu'elle vise, puis
 * {@link Duelist} décide et rédige la commande. Les données préparées sont lues chez leur propriétaire, sans
 * cache.
 */
@Service
public class RoomPreparationService implements CreateChallengeUseCase,
        CreateSharedRoomUseCase,
        CreateBotRoomUseCase {

    private final DuelistPort duelists;

    public RoomPreparationService(DuelistPort duelists) {
        this.duelists = duelists;
    }

    /** Défi ou revanche : la partie d'origine n'est lue que pour une revanche. */
    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> challenge(CreateChallengeCommand command) {
        CompletableFuture<Duelist> duelist = duelists.duelist(command.challenger());
        CompletableFuture<OpponentStatus> opponent = duelists.opponent(command.opponentId());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        CompletableFuture<Optional<RematchSource>> rematch = rematchSource(command.sourceGameId());
        return CompletableFuture.allOf(duelist, opponent, topic, rematch).thenApply(_ ->
                duelist.join().challenge(
                        command,
                        opponent.join(),
                        topic.join(),
                        rematch.join(),
                        Instant.now()));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateSharedRoomCommand command) {
        CompletableFuture<Duelist> duelist = duelists.duelist(command.initiator());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        return duelist.thenCombine(topic, (launcher, playable) ->
                launcher.openSharedRoom(command, playable, Instant.now()));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateBotRoomCommand command) {
        CompletableFuture<Duelist> duelist = duelists.duelist(command.initiator());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        return duelist.thenCombine(topic, (launcher, playable) ->
                launcher.openBotRoom(command, playable, Instant.now()));
    }

    private CompletableFuture<Optional<RematchSource>> rematchSource(@Nullable GameIdentifier sourceGameId) {
        if (sourceGameId == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return duelists.rematchSource(sourceGameId);
    }
}
