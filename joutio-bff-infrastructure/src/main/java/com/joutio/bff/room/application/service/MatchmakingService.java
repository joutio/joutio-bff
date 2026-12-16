package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.aggregate.DuelistAggregate;
import com.joutio.bff.room.domain.command.EnterMatchmakingCommand;
import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.domain.port.in.EnterMatchmakingUseCase;
import com.joutio.bff.room.domain.port.out.DuelistPort;
import com.joutio.bff.room.domain.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.domain.port.out.RoomReadPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Appariement public (« Défier le monde ») : préparation de {@code enter-matchmaking} par {@link DuelistAggregate}
 * (duelliste, sujet et couverture linguistique lus en parallèle), annulation par départ constaté.
 */
@Service
public class MatchmakingService implements EnterMatchmakingUseCase, CancelMatchmakingUseCase {

    private final DuelistPort duelists;
    private final RoomReadPort roomReads;
    private final MatchmakingCommandPort matchmaking;

    public MatchmakingService(DuelistPort duelists, RoomReadPort roomReads, MatchmakingCommandPort matchmaking) {
        this.duelists = duelists;
        this.roomReads = roomReads;
        this.matchmaking = matchmaking;
    }

    @Override
    public CompletableFuture<MatchmakingCommand.StartMatchmakingCommand> enter(EnterMatchmakingCommand command) {
        CompletableFuture<DuelistSnapshot> duelist = duelists.duelist(command.playerId());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        CompletableFuture<TopicLanguageCoverage> coverage = duelists.coverage(command.topicId());
        return CompletableFuture.allOf(duelist, topic, coverage).thenApply(_ ->
                DuelistAggregate.from(duelist.join()).enterMatchmaking(
                        command,
                        topic.join(),
                        coverage.join(),
                        Instant.now()));
    }

    /**
     * Annulation d'une recherche, par départ constaté ({@code PLAYER_LEFT}) : un ticket purgé (état terminal et
     * rétention) répond 404 plutôt qu'une {@code AggregateDeletedException}.
     */
    @Override
    public CompletableFuture<Void> cancel(MatchmakingIdentifier id,
                                          PlayerIdentifier playerId,
                                          MatchmakingCancelReason reason) {
        return roomReads.matchmaking(id).thenCompose(ticket -> {
            if (ticket == null) {
                throw new MatchmakingProblems.MatchmakingNotFoundProblem(id);
            }
            return matchmaking.cancel(new MatchmakingCommand.CancelMatchmakingCommand(
                    id,
                    playerId,
                    reason,
                    Instant.now()));
        });
    }
}
