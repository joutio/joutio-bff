package com.joutio.bff.application;

import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.model.Matchmaking;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.progression.domain.model.ProgressionResponse;
import com.joutio.theme.domain.model.QuestionLanguageCoverage;
import com.joutio.theme.domain.query.QuestionQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Appariement public (« Défier le monde ») : préparation de {@code enter-matchmaking} (Elo et langue du joueur,
 * couverture linguistique du sujet, joueurs en relation de blocage), annulation par départ constaté, historique du
 * ticket. La préparation voyage dans la commande : la saga compare localement, sans requête bloquante.
 */
@Service
public class Matchmakings {

    private static final int DEFAULT_RATING = 200;

    private final QueryGateway queryGateway;
    private final CommandGateway commandGateway;
    private final RoomService rooms;
    private final UserBlockService blocks;

    public Matchmakings(QueryGateway queryGateway, CommandGateway commandGateway, RoomService rooms,
                        UserBlockService blocks) {
        this.queryGateway = queryGateway;
        this.commandGateway = commandGateway;
        this.rooms = rooms;
        this.blocks = blocks;
    }

    public CompletableFuture<MatchmakingCommand.CreateMatchmakingCommand> enter(String playerId, String topicId) {
        var language = rooms.language(playerId);
        var progression = rooms.progression(playerId).exceptionally(_ -> null);
        var coverage = TopicPlayability.requirePlayable(queryGateway, topicId)
                .thenCompose(_ -> queryGateway.query(new QuestionQuery.GetTopicLanguageCoverageQuery(topicId),
                        QueryResponseTypes.multipleInstancesOf(QuestionLanguageCoverage.class)));
        // Jamais apparié à un joueur en relation de blocage, dans un sens ou dans l'autre.
        var blocked = blocks.relations(playerId);
        return CompletableFuture.allOf(language, progression, coverage, blocked).thenApply(_ ->
                new MatchmakingCommand.CreateMatchmakingCommand(UUID.randomUUID().toString(), playerId, topicId,
                        ratingOf(progression.join()), Set.of(language.join()), coverageOf(coverage.join()),
                        blocked.join()));
    }

    /**
     * Annulation d'une recherche, par départ constaté ({@code PresenceChannelListener}, {@code PLAYER_LEFT}) : un
     * ticket purgé (état terminal et rétention) répond 404 plutôt qu'une {@code AggregateDeletedException}.
     */
    public CompletableFuture<Void> cancel(String playerId, String ticketId, String reason) {
        return queryGateway.query(new MatchmakingQuery.GetMatchmakingByIdQuery(ticketId),
                        QueryResponseTypes.instanceOf(Matchmaking.class))
                .thenCompose(_ -> commandGateway.send(
                        new MatchmakingCommand.CancelMatchmakingCommand(ticketId, playerId, reason)))
                .thenAccept(_ -> {
                });
    }

    /** Événements du ticket, du plus ancien au plus récent : repli de l'écran à l'ouverture. */
    public CompletableFuture<List<EventEnvelope>> events(String ticketId) {
        return queryGateway.query(new MatchmakingQuery.GetMatchmakingEventsQuery(ticketId),
                QueryResponseTypes.multipleInstancesOf(EventEnvelope.class));
    }

    private static int ratingOf(ProgressionResponse progress) {
        return progress == null ? DEFAULT_RATING : Math.max(0, progress.rating());
    }

    /** Theme → modèle local de matchmaking : un {@code *-domain} ne dépend jamais d'un autre service. */
    private static TopicLanguageCoverage coverageOf(List<QuestionLanguageCoverage> coverage) {
        return new TopicLanguageCoverage(coverage.stream()
                .map(entry -> new TopicLanguageCoverage.LanguageCoverage(entry.languages(), entry.approvedCount()))
                .toList());
    }
}
