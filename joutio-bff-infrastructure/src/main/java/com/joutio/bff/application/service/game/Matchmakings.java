package com.joutio.bff.application.service.game;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.application.service.player.UserBlockService;
import com.joutio.bff.application.policy.TopicPlayability;

import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.query.QuestionLanguageCoverage;
import com.joutio.theme.domain.query.QuestionQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Appariement public (« Défier le monde ») : préparation de {@code enter-matchmaking} (Elo et langue du joueur,
 * couverture linguistique du sujet, joueurs en relation de blocage), annulation par départ constaté. La préparation
 * voyage dans la commande : la saga compare localement, sans requête bloquante.
 */
@Component
@Service
public class Matchmakings {

    private static final Rating DEFAULT_RATING = new Rating(200);

    private final QueryGateway queryGateway;
    private final CommandGateway commandGateway;
    private final RoomService rooms;
    private final UserBlockService blocks;

    public Matchmakings(QueryGateway queryGateway,
                        CommandGateway commandGateway,
                        RoomService rooms,
                        UserBlockService blocks) {
        this.queryGateway = queryGateway;
        this.commandGateway = commandGateway;
        this.rooms = rooms;
        this.blocks = blocks;
    }

    public CompletableFuture<MatchmakingCommand.StartMatchmakingCommand> enter(String playerId, String topicId) {
        var language = rooms.language(playerId);
        var progression = rooms.progression(playerId).exceptionally(_ -> null);
        var coverage = TopicPlayability.requirePlayable(queryGateway, topicId)
                .thenCompose(_ -> queryGateway.query(
                        new QuestionQuery.GetTopicLanguageCoverageQuery(
                                new com.joutio.theme.domain.identifier.TopicIdentifier(topicId)),
                        QueryResponseTypes.multipleInstancesOf(QuestionLanguageCoverage.class)));
        // Jamais apparié à un joueur en relation de blocage, dans un sens ou dans l'autre.
        var blocked = blocks.relations(playerId);
        return CompletableFuture.allOf(language, progression, coverage, blocked).thenApply(_ ->
                new MatchmakingCommand.StartMatchmakingCommand(
                        new MatchmakingIdentifier(UUID.randomUUID().toString()),
                        new PlayerIdentifier(playerId),
                        new TopicIdentifier(topicId),
                        ratingOf(progression.join()),
                        Set.of(language.join()),
                        coverageOf(coverage.join()),
                        excluded(blocked.join()),
                        Instant.now()));
    }

    /**
     * Annulation d'une recherche, par départ constaté ({@code PLAYER_LEFT}) : un ticket purgé (état terminal et
     * rétention) répond 404 plutôt qu'une {@code AggregateDeletedException}.
     */
    public CompletableFuture<Void> cancel(String playerId, String ticketId, MatchmakingCancelReason reason) {
        MatchmakingIdentifier id = new MatchmakingIdentifier(ticketId);
        return queryGateway.query(new MatchmakingQuery.GetMatchmakingQuery(id),
                        QueryResponseTypes.instanceOf(Matchmaking.class))
                .thenCompose(ticket -> {
                    if (ticket == null) {
                        throw new MatchmakingProblems.MatchmakingNotFoundProblem(id);
                    }
                    return commandGateway.send(new MatchmakingCommand.CancelMatchmakingCommand(
                            id,
                            new PlayerIdentifier(playerId),
                            reason,
                            Instant.now()));
                })
                .thenAccept(_ -> {
                });
    }

    private static Rating ratingOf(@Nullable DuelProgress progress) {
        Rating rating = RoomService.rating(progress);
        if (rating == null) {
            return DEFAULT_RATING;
        }
        return rating;
    }

    private static ExcludedPlayers excluded(Set<String> playerIds) {
        Set<PlayerIdentifier> values = new HashSet<>();
        for (String playerId : playerIds) {
            values.add(new PlayerIdentifier(playerId));
        }
        return new ExcludedPlayers(values);
    }

    /** Theme → modèle local de matchmaking : un {@code *-domain} ne dépend jamais d'un autre service. */
    private static TopicLanguageCoverage coverageOf(List<QuestionLanguageCoverage> coverage) {
        return new TopicLanguageCoverage(coverage.stream()
                .map(entry -> new TopicLanguageCoverage.LanguageCoverage(entry.languages(), entry.approvedCount()))
                .toList());
    }
}
