package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.player.domain.query.PlayerLockerQuery;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerPresenceQuery;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.PseudonymAvailability;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Profils, réglages, casier, présences, suivis et blocages, tels que player les sert. */
@Component
public class PlayerReads {

    private final QueryGateway queries;

    public PlayerReads(QueryGateway queries) {
        this.queries = queries;
    }

    /** Le profil public du joueur, {@code null} tant que la projection ne l'a pas écrit (inscription toute fraîche). */
    public CompletableFuture<@Nullable PlayerProfile> profile(UserIdentifier playerId) {
        return queries.query(new ProfileQuery.GetProfileQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
    }

    /**
     * Les profils publics de ces joueurs, en une requête, dans un ordre quelconque ; un joueur sans profil est absent.
     * Les identifiants viennent d'un autre service : ils passent par leur valeur.
     */
    public CompletableFuture<List<PlayerProfile>> profiles(Collection<String> playerIds) {
        if (playerIds.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        List<PlayerIdentifier> ids = playerIds.stream().distinct().map(PlayerIdentifier::new).toList();
        return queries.query(new ProfileQuery.GetProfilesByIdsQuery(ids),
                QueryResponseTypes.multipleInstancesOf(PlayerProfile.class));
    }

    /** Les réglages du joueur, valeurs par défaut avant tout réglage. */
    public CompletableFuture<PlayerSettings> settings(UserIdentifier playerId) {
        return queries.query(new ProfileQuery.GetProfileSettingsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerSettings.class));
    }

    /** Les sujets que le joueur suit, du plus récent au plus ancien. */
    public CompletableFuture<List<PlayerTopicFollow>> followedTopics(UserIdentifier playerId) {
        return queries.query(new RelationQuery.GetFollowedTopicsQuery(playerOf(playerId)),
                QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class));
    }

    /** Le suivi du sujet par le joueur, {@code null} s'il ne l'a jamais suivi. */
    public CompletableFuture<@Nullable PlayerTopicFollow> topicFollow(UserIdentifier playerId, String topicId) {
        return queries.query(new RelationQuery.GetPlayerTopicFollowQuery(playerOf(playerId),
                new TopicIdentifier(topicId)),
                QueryResponseTypes.instanceOf(PlayerTopicFollow.class));
    }

    /** Les abonnés et abonnements du joueur, à zéro tant que personne ne le suit ni n'est suivi. */
    public CompletableFuture<PlayerPopularity> popularity(String playerId) {
        return queries.query(new RelationQuery.GetPlayerPopularityQuery(new PlayerIdentifier(playerId)),
                QueryResponseTypes.instanceOf(PlayerPopularity.class));
    }

    /** La présence du joueur, hors ligne s'il n'a jamais été vu. */
    public CompletableFuture<PlayerPresence> presence(String playerId) {
        return queries.query(new PlayerPresenceQuery.GetPresenceQuery(new PlayerIdentifier(playerId)),
                QueryResponseTypes.instanceOf(PlayerPresence.class));
    }

    /** Les présences de ces joueurs, en une requête, une par joueur. */
    public CompletableFuture<List<PlayerPresence>> presences(Collection<String> playerIds) {
        if (playerIds.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        List<PlayerIdentifier> ids = playerIds.stream().distinct().map(PlayerIdentifier::new).toList();
        return queries.query(new PlayerPresenceQuery.GetPresencesQuery(ids),
                QueryResponseTypes.multipleInstancesOf(PlayerPresence.class));
    }

    /** Le suivi de {@code followedId} par {@code followerId}, {@code null} s'il n'a jamais existé. */
    public CompletableFuture<@Nullable PlayerFollow> follow(UserIdentifier followerId, String followedId) {
        return queries.query(new RelationQuery.GetPlayerFollowQuery(playerOf(followerId),
                new PlayerIdentifier(followedId)), QueryResponseTypes.instanceOf(PlayerFollow.class));
    }

    /** Le blocage de {@code blockedId} par {@code blockerId}, {@code null} s'il n'a jamais existé. */
    public CompletableFuture<@Nullable PlayerBlock> block(String blockerId, String blockedId) {
        return queries.query(new RelationQuery.GetPlayerBlockQuery(new PlayerIdentifier(blockerId),
                new PlayerIdentifier(blockedId)), QueryResponseTypes.instanceOf(PlayerBlock.class));
    }

    /** Une page des suivis en cours, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<PlayerFollow>> follows(SearchRequest request) {
        return queries.query(new RelationQuery.GetFollowsQuery(request),
                QueryResponseTypes.searchResponseOf(PlayerFollow.class));
    }

    /** Une page des blocages en cours, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<PlayerBlock>> blocks(SearchRequest request) {
        return queries.query(new RelationQuery.GetBlocksQuery(request),
                QueryResponseTypes.searchResponseOf(PlayerBlock.class));
    }

    /** Les {@code limit} profils dont le pseudonyme contient {@code text}, par ordre alphabétique. */
    public CompletableFuture<List<PlayerProfile>> suggestions(String text, int limit) {
        return queries.query(new ProfileQuery.GetProfileSuggestionsQuery(text, limit),
                QueryResponseTypes.multipleInstancesOf(PlayerProfile.class));
    }

    /** Le casier du joueur, vide avant tout fait. */
    public CompletableFuture<PlayerLocker> locker(UserIdentifier playerId) {
        return queries.query(new PlayerLockerQuery.GetPlayerLockerQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerLocker.class));
    }

    /** La disponibilité de {@code pseudonym} pour le joueur ; le sien est disponible. */
    public CompletableFuture<PseudonymAvailability> pseudonymAvailability(UserIdentifier playerId, String pseudonym) {
        return queries.query(new ProfileQuery.CheckPseudonymAvailabilityQuery(pseudonym, playerOf(playerId)),
                QueryResponseTypes.instanceOf(PseudonymAvailability.class));
    }

    /** Le profil public du joueur à chaque changement, à partir de maintenant. */
    public Flux<PlayerProfile> watchProfile(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProfileQuery.GetProfileQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerProfile.class), QueryResponseTypes.instanceOf(PlayerProfile.class));
    }

    /** Les réglages du joueur à chaque changement, à partir de maintenant. */
    public Flux<PlayerSettings> watchSettings(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new ProfileQuery.GetProfileSettingsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerSettings.class), QueryResponseTypes.instanceOf(PlayerSettings.class));
    }

    /** Chaque suivi de sujet du joueur qui change (suivi ou arrêté), à partir de maintenant. */
    public Flux<PlayerTopicFollow> watchFollowedTopics(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new RelationQuery.WatchFollowedTopicsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerTopicFollow.class),
                QueryResponseTypes.instanceOf(PlayerTopicFollow.class));
    }

    /** Chaque suivi dont le joueur est l'une des parties, à partir de maintenant. */
    public Flux<PlayerFollow> watchFollows(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new RelationQuery.WatchFollowsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerFollow.class), QueryResponseTypes.instanceOf(PlayerFollow.class));
    }

    /** Chaque blocage dont le joueur est l'une des parties, à partir de maintenant. */
    public Flux<PlayerBlock> watchBlocks(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new RelationQuery.WatchBlocksQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerBlock.class), QueryResponseTypes.instanceOf(PlayerBlock.class));
    }

    /** Le casier du joueur à chaque changement, à partir de maintenant. */
    public Flux<PlayerLocker> watchLocker(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new PlayerLockerQuery.GetPlayerLockerQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(PlayerLocker.class), QueryResponseTypes.instanceOf(PlayerLocker.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}
