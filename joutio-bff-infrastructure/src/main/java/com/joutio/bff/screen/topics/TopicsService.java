package com.joutio.bff.screen.topics;

import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lit l'écran Sujets : « Mes thèmes » devient un filtre (les suivis lus chez player), puis theme sert en parallèle la
 * page et les univers comptés. Sans aucun sujet suivi, « Sujets suivis » est vide sans lecture chez theme.
 */
@Service
public class TopicsService {

    private final TopicReads topics;
    private final PlayerReads players;

    public TopicsService(TopicReads topics, PlayerReads players) {
        this.topics = topics;
        this.players = players;
    }

    public CompletableFuture<TopicsScreen> screen(UserIdentifier playerId, TopicsScreenRequest request) {
        TopicsScope scope = Objects.requireNonNullElse(request.scope(), TopicsScope.ALL);
        TopicsSort sort = Objects.requireNonNullElse(request.sort(), TopicsSort.POPULAR);
        List<TopicCategory> categories = Objects.requireNonNullElse(request.categories(), List.of());
        PageRequest page = ScreenPages.of(request.page(), request.size());
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        return scopeOf(playerId, scope).thenCompose(filters -> {
            if (filters.isEmpty()) {
                return CompletableFuture.completedFuture(new TopicsScreen(universes(List.of()), ScreenPages.empty(page)));
            }
            CompletableFuture<List<TopicFacetCount>> counts =
                    topics.facets(TopicsSearch.universes(filters.get(), request.q()));
            CompletableFuture<SearchResponse<TopicCard>> cards =
                    topics.cards(TopicsSearch.page(filters.get(), request.q(), categories, sort, page));
            return CompletableFuture.allOf(settings, counts, cards).thenApply(_ -> new TopicsScreen(
                    universes(counts.join()),
                    ScreenPages.withContent(cards.join(), TopicItem.of(cards.join().content(),
                            settings.join().language()))));
        });
    }

    /** Les filtres de « Mes thèmes » ; vide quand le joueur ne veut que ses suivis et n'en a aucun. */
    private CompletableFuture<Optional<List<FilterRequest>>> scopeOf(UserIdentifier playerId, TopicsScope scope) {
        return switch (scope) {
            case ALL -> CompletableFuture.completedFuture(Optional.of(TopicsSearch.published(null)));
            case MINE -> CompletableFuture.completedFuture(Optional.of(TopicsSearch.createdBy(playerId.value())));
            case FOLLOWED -> players.followedTopics(playerId).thenApply(follows -> {
                if (follows.isEmpty()) {
                    return Optional.empty();
                }
                return Optional.of(TopicsSearch.published(
                        follows.stream().map(follow -> follow.topicId().value()).toList()));
            });
        };
    }

    /** Chaque univers, dans leur ordre, avec son compte (zéro compris). */
    private static List<TopicsScreen.Universe> universes(List<TopicFacetCount> counts) {
        Map<TopicCategory, Long> byCategory = new EnumMap<>(TopicCategory.class);
        for (TopicFacetCount count : counts) {
            byCategory.merge(count.category(), count.count(), Long::sum);
        }
        return List.of(TopicCategory.values()).stream()
                .map(category -> new TopicsScreen.Universe(category, byCategory.getOrDefault(category, 0L)))
                .toList();
    }
}
