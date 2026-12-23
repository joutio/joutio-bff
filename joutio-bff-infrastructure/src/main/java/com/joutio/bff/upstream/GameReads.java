package com.joutio.bff.upstream;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.TopicIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les parties, telles que game les sert. */
@Component
public class GameReads {

    private final QueryGateway queries;
    private final Duration projectionGrace;

    public GameReads(QueryGateway queries, @Value("${joutio.projection-grace:5s}") Duration projectionGrace) {
        this.queries = queries;
        this.projectionGrace = projectionGrace;
    }

    /** La partie, {@code null} tant que la projection ne l'a pas écrite. */
    public CompletableFuture<@Nullable Game> game(GameIdentifier gameId) {
        return queries.query(new GameQuery.GetGameQuery(gameId), QueryResponseTypes.instanceOf(Game.class));
    }

    /**
     * La partie que l'arène désigne : attendue jusqu'à {@code joutio.projection-grace} si sa projection ne l'a pas
     * encore écrite (le salon vient de la créer), {@code null} au-delà.
     */
    public CompletableFuture<@Nullable Game> projectedGame(GameIdentifier gameId) {
        return SubscriptionQueries.projected(queries, new GameQuery.GetGameQuery(gameId), Game.class, projectionGrace);
    }

    /** Les parties en cours du joueur, les plus récentes d'abord. */
    public CompletableFuture<List<Game>> activeGames(UserIdentifier playerId) {
        return queries.query(new GameQuery.GetActiveGamesQuery(playerOf(playerId)),
                QueryResponseTypes.multipleInstancesOf(Game.class));
    }

    /** La partie à chaque changement, à partir de maintenant. */
    public Flux<Game> watchGame(GameIdentifier gameId) {
        return SubscriptionQueries.updates(queries, new GameQuery.GetGameQuery(gameId),
                QueryResponseTypes.instanceOf(Game.class), QueryResponseTypes.instanceOf(Game.class));
    }

    /** Chaque partie du joueur créée ou dont le statut change, à partir de maintenant. */
    public Flux<Game> watchGames(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new GameQuery.WatchGamesQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(Game.class), QueryResponseTypes.instanceOf(Game.class));
    }

    /** Une page de l'historique du joueur, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<Game>> history(String playerId, SearchRequest request) {
        return queries.query(new GameQuery.GetPlayerHistoryQuery(new PlayerIdentifier(playerId), request),
                QueryResponseTypes.searchResponseOf(Game.class));
    }

    /** Le nombre de questions distinctes du sujet auxquelles le joueur a répondu. */
    public CompletableFuture<Integer> completion(UserIdentifier playerId, String topicId) {
        return queries.query(new GameQuery.GetTopicCompletionQuery(playerOf(playerId),
                new TopicIdentifier(topicId)), QueryResponseTypes.instanceOf(Integer.class));
    }

    /** Le bilan des duels terminés de {@code playerId} contre {@code againstId}. */
    public CompletableFuture<HeadToHead> headToHead(UserIdentifier playerId, String againstId) {
        return queries.query(new GameQuery.GetHeadToHeadQuery(playerOf(playerId), new PlayerIdentifier(againstId)),
                QueryResponseTypes.instanceOf(HeadToHead.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}
