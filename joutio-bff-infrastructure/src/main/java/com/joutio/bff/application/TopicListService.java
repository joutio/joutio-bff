package com.joutio.bff.application;

import com.joutio.bff.infrastructure.in.api.response.PageResponse;
import com.joutio.bff.infrastructure.in.api.response.TopicCategoryView;
import com.joutio.bff.infrastructure.in.api.response.TopicFacetsView;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.model.TopicCardResponse;
import com.joutio.theme.domain.model.TopicCardsPage;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicFacetCount;
import com.joutio.theme.domain.model.TopicSort;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Le catalogue des sujets en cartes ({@link TopicCardResponse}, sans le suivi du lecteur : le client le compose depuis
 * les sujets suivis, {@code GET /api/topics/followed}) : relais de theme, qui filtre aussi les sujets suivis par le lecteur.
 */
@Service
public class TopicListService {

    private final QueryGateway queryGateway;

    public TopicListService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public List<TopicCategoryView> categories() {
        return List.of(TopicCategory.values()).stream()
                .map(category -> new TopicCategoryView(category.name(), category.label()))
                .toList();
    }

    public CompletableFuture<PageResponse<TopicCardResponse>> list(String viewerId, String query, TopicCategory category,
                                                                   boolean followedOnly, TopicSort sort,
                                                                   int page, int size) {
        String followedBy = followedOnly ? viewerId : null;
        return queryGateway.query(new TopicQuery.GetTopicCardsPageQuery(query, category, followedBy, sort, page, size),
                        QueryResponseTypes.instanceOf(TopicCardsPage.class))
                .thenApply(cards -> PageResponse.of(cards.content(), cards.page(), cards.size(), cards.totalElements()));
    }

    /**
     * Sujets recommandés pour des centres d'intérêt (« Pour toi » de l'accueil, premier sujet de l'onboarding) : relais
     * de theme, univers après univers, hors sujets exclus (les suivis du joueur, passés par le client).
     */
    public CompletableFuture<List<TopicCardResponse>> recommended(List<TopicCategory> interests,
                                                                  List<String> excludedTopicIds, int perCategory) {
        return queryGateway.query(new TopicQuery.GetRecommendedTopicsQuery(interests, excludedTopicIds, perCategory),
                QueryResponseTypes.multipleInstancesOf(TopicCardResponse.class));
    }

    /** Facettes du catalogue, éventuellement restreintes aux sujets suivis. */
    public CompletableFuture<TopicFacetsView> facets(String viewerId, String query, boolean followedOnly) {
        return queryGateway.query(new TopicQuery.TopicFacetsQuery(query, followedOnly ? viewerId : null),
                        QueryResponseTypes.multipleInstancesOf(TopicFacetCount.class))
                .thenApply(counts -> {
                    Map<TopicCategory, Long> byCategory = counts.stream().collect(Collectors.toMap(
                            TopicFacetCount::category, TopicFacetCount::count, Long::sum, LinkedHashMap::new));
                    return new TopicFacetsView(byCategory.values().stream().mapToLong(Long::longValue).sum(),
                            List.of(TopicCategory.values()).stream()
                                    .map(category -> new TopicFacetsView.CategoryFacetView(category.name(),
                                            category.label(), byCategory.getOrDefault(category, 0L)))
                                    .toList());
                });
    }
}
