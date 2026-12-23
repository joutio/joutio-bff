package com.joutio.bff.upstream;

import reactor.core.publisher.Flux;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.ChallengeQuery;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Défis, salles et recherches, tels que matchmaking les sert. */
@Component
public class MatchmakingReads {

    private final QueryGateway queries;
    private final Duration projectionGrace;

    public MatchmakingReads(QueryGateway queries, @Value("${joutio.projection-grace:5s}") Duration projectionGrace) {
        this.queries = queries;
        this.projectionGrace = projectionGrace;
    }

    /** La salle, {@code null} tant que la projection ne l'a pas écrite ou après sa purge. */
    public CompletableFuture<@Nullable Room> room(RoomIdentifier roomId) {
        return queries.query(new RoomQuery.GetRoomQuery(roomId), QueryResponseTypes.instanceOf(Room.class));
    }

    /**
     * La salle qu'un écran ou une entrée désigne : attendue jusqu'à {@code joutio.projection-grace} si sa projection
     * ne l'a pas encore écrite (salle tout juste créée), {@code null} au-delà (salle inconnue ou purgée).
     */
    public CompletableFuture<@Nullable Room> projectedRoom(RoomIdentifier roomId) {
        return SubscriptionQueries.projected(queries, new RoomQuery.GetRoomQuery(roomId), Room.class, projectionGrace);
    }

    /** Une page de défis, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<Challenge>> challenges(SearchRequest request) {
        return queries.query(new ChallengeQuery.SearchChallengesQuery(request),
                QueryResponseTypes.searchResponseOf(Challenge.class));
    }

    /** Les salles en cours du joueur, des plus récentes aux plus anciennes. */
    public CompletableFuture<List<Room>> rooms(UserIdentifier playerId) {
        return queries.query(new RoomQuery.GetRoomsByPlayerQuery(playerOf(playerId)),
                QueryResponseTypes.multipleInstancesOf(Room.class));
    }

    /** Chaque défi changé dont le joueur est l'une des parties, à partir de maintenant. */
    public Flux<Challenge> watchChallenges(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ChallengeQuery.WatchChallengesQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(Challenge.class), QueryResponseTypes.instanceOf(Challenge.class));
    }

    /** Chaque salle changée dont le joueur est participant, à partir de maintenant. */
    public Flux<Room> watchRooms(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new RoomQuery.WatchRoomsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(Room.class), QueryResponseTypes.instanceOf(Room.class));
    }

    /** La salle à chaque changement, à partir de maintenant. */
    public Flux<Room> watchRoom(RoomIdentifier roomId) {
        return SubscriptionQueries.updates(queries, new RoomQuery.GetRoomQuery(roomId),
                QueryResponseTypes.instanceOf(Room.class), QueryResponseTypes.instanceOf(Room.class));
    }

    /** La recherche d'adversaire, {@code null} tant que la projection ne l'a pas écrite ou après sa purge. */
    public CompletableFuture<@Nullable Matchmaking> matchmaking(MatchmakingIdentifier matchmakingId) {
        return queries.query(new MatchmakingQuery.GetMatchmakingQuery(matchmakingId),
                QueryResponseTypes.instanceOf(Matchmaking.class));
    }

    /**
     * La recherche qu'un écran désigne : attendue jusqu'à {@code joutio.projection-grace} si sa projection ne l'a pas
     * encore écrite, {@code null} au-delà.
     */
    public CompletableFuture<@Nullable Matchmaking> projectedMatchmaking(MatchmakingIdentifier matchmakingId) {
        return SubscriptionQueries.projected(queries, new MatchmakingQuery.GetMatchmakingQuery(matchmakingId),
                Matchmaking.class, projectionGrace);
    }

    /** La recherche d'adversaire à chaque changement, à partir de maintenant. */
    public Flux<Matchmaking> watchMatchmaking(MatchmakingIdentifier matchmakingId) {
        return SubscriptionQueries.updates(queries, new MatchmakingQuery.GetMatchmakingQuery(matchmakingId),
                QueryResponseTypes.instanceOf(Matchmaking.class), QueryResponseTypes.instanceOf(Matchmaking.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}
