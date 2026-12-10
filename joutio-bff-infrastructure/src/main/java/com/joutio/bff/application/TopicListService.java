package com.joutio.bff.application;

import com.joutio.bff.infrastructure.in.api.response.TopicCategoryView;
import com.joutio.bff.infrastructure.in.api.response.TopicFacetsView;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Le catalogue publié en cartes ({@link TopicCard}), relayé depuis theme : les paramètres typés de la route deviennent
 * une {@link SearchRequest} ; les sujets suivis par le lecteur sont lus chez player, puis passés en filtre.
 */
@Service
public class TopicListService {

    /** Tri du catalogue. */
    public enum TopicSort {
        /** Les plus suivis. */
        POPULAR,
        /** Les plus joués. */
        MOST_PLAYED,
        /** Par nom. */
        ALPHA,
        /** Les plus frais (publication, questions approuvées). */
        RECENT,
        /** Parties créées sur 24 h, puis toutes les parties, puis le nom (« En ce moment »). */
        TRENDING
    }

    private final QueryGateway queryGateway;

    public TopicListService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public List<TopicCategoryView> categories() {
        return List.of(TopicCategory.values())
                .stream()
                .map(category -> new TopicCategoryView(category.name(), category.label()))
                .toList();
    }

    /** {@code TRENDING} se rabat sur les plus joués parmi les sujets suivis. */
    public CompletableFuture<SearchResponse<TopicCard>> list(String viewerId,
                                                            @Nullable String query,
                                                            @Nullable TopicCategory category,
                                                            boolean followedOnly,
                                                            TopicSort sort,
                                                            int page,
                                                            int size) {
        if (sort == TopicSort.TRENDING && !followedOnly) {
            return trending(page, size);
        }
        return filters(viewerId, query, category, followedOnly).thenCompose(filters -> {
            if (filters == null) {
                return CompletableFuture.completedFuture(empty(page, size));
            }
            SearchRequest request = Searches.of(filters, order(sort), page, size);
            return queryGateway.query(new TopicQuery.SearchTopicCardsQuery(request),
                    QueryResponseTypes.searchResponseOf(TopicCard.class));
        });
    }

    /**
     * Sujets recommandés pour des centres d'intérêt (« Pour toi » de l'accueil, premier sujet de l'onboarding) : relais
     * de theme, univers après univers, hors sujets exclus (les suivis du joueur, passés par le client).
     */
    public CompletableFuture<List<TopicCard>> recommended(List<TopicCategory> interests,
                                                          List<String> excludedTopicIds,
                                                          int perCategory) {
        List<TopicIdentifier> excluded = excludedTopicIds.stream().map(TopicIdentifier::new).toList();
        return queryGateway.query(new TopicQuery.GetRecommendedTopicsQuery(interests, excluded, perCategory),
                QueryResponseTypes.multipleInstancesOf(TopicCard.class));
    }

    /** Facettes du catalogue, éventuellement restreintes aux sujets suivis ; toutes les catégories figurent. */
    public CompletableFuture<TopicFacetsView> facets(String viewerId, @Nullable String query, boolean followedOnly) {
        return filters(viewerId, query, null, followedOnly).thenCompose(filters -> {
            if (filters == null) {
                return CompletableFuture.completedFuture(facetsView(List.of()));
            }
            SearchRequest request = Searches.of(filters, order(TopicSort.POPULAR), 0, 1);
            return queryGateway.query(new TopicQuery.GetTopicFacetsQuery(request),
                            QueryResponseTypes.multipleInstancesOf(TopicFacetCount.class))
                    .thenApply(TopicListService::facetsView);
        });
    }

    private CompletableFuture<SearchResponse<TopicCard>> trending(int page, int size) {
        if (page > 0) {
            return CompletableFuture.completedFuture(empty(page, size));
        }
        return queryGateway.query(new TopicQuery.GetTrendingTopicCardsQuery(size),
                        QueryResponseTypes.multipleInstancesOf(TopicCard.class))
                .thenApply(cards -> new SearchResponse<>(
                        cards,
                        0,
                        size,
                        cards.size(),
                        1,
                        List.of(),
                        true,
                        true,
                        cards.isEmpty()));
    }

    /** Les filtres du catalogue publié ; {@code null} quand le lecteur ne suit aucun sujet et n'en veut pas d'autres. */
    private CompletableFuture<@Nullable List<FilterRequest>> filters(String viewerId,
                                                                    @Nullable String query,
                                                                    @Nullable TopicCategory category,
                                                                    boolean followedOnly) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(Searches.equalTo("status", TopicStatus.PUBLISHED.name()));
        if (query != null && !query.isBlank()) {
            filters.add(Searches.contains("searchText", SearchText.of(query).value()));
        }
        if (category != null) {
            filters.add(Searches.equalTo("category", category.name()));
        }
        if (!followedOnly) {
            return CompletableFuture.completedFuture(filters);
        }
        RelationQuery.GetFollowedTopicsQuery followedQuery = new RelationQuery.GetFollowedTopicsQuery(
                new com.joutio.player.domain.identifier.PlayerIdentifier(viewerId));
        return queryGateway.query(followedQuery, QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class))
                .thenApply(follows -> {
                    if (follows.isEmpty()) {
                        return null;
                    }
                    List<String> topicIds = follows.stream().map(follow -> follow.topicId().value()).toList();
                    filters.add(Searches.in("topicId", topicIds));
                    return filters;
                });
    }

    private static SortRequest order(TopicSort sort) {
        return switch (sort) {
            case POPULAR -> Searches.descending("followers");
            case MOST_PLAYED, TRENDING -> Searches.descending("games");
            case ALPHA -> Searches.ascending("nameFr");
            case RECENT -> Searches.descending("freshAt");
        };
    }

    private static SearchResponse<TopicCard> empty(int page, int size) {
        return new SearchResponse<>(List.of(), page, size, 0, 0, List.of(), true, true, true);
    }

    private static TopicFacetsView facetsView(List<TopicFacetCount> counts) {
        Map<TopicCategory, Long> byCategory = new EnumMap<>(TopicCategory.class);
        for (TopicFacetCount count : counts) {
            byCategory.merge(count.category(), count.count(), Long::sum);
        }
        long total = byCategory.values().stream().mapToLong(Long::longValue).sum();
        List<TopicFacetsView.CategoryFacetView> categories = List.of(TopicCategory.values())
                .stream()
                .map(category -> new TopicFacetsView.CategoryFacetView(
                        category.name(),
                        category.label(),
                        byCategory.getOrDefault(category, 0L)))
                .toList();
        return new TopicFacetsView(total, categories);
    }
}
