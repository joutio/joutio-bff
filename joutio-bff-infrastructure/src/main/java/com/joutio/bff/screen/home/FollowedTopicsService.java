package com.joutio.bff.screen.home;

import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lit l'onglet Suivis : les sujets suivis et la langue du joueur, puis, en parallèle, leurs univers et la page
 * demandée ; rien chez theme si le joueur ne suit aucun sujet.
 */
@Service
public class FollowedTopicsService {

    private final PlayerReads players;
    private final TopicReads topics;

    public FollowedTopicsService(PlayerReads players, TopicReads topics) {
        this.players = players;
        this.topics = topics;
    }

    public CompletableFuture<FollowedTopicsScreen> screen(UserIdentifier playerId, FollowedTopicsScreenRequest request) {
        PageRequest page = ScreenPages.of(request.page(), request.size());
        CompletableFuture<List<PlayerTopicFollow>> followed = players.followedTopics(playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        return CompletableFuture.allOf(followed, settings).thenCompose(_ -> {
            List<String> topicIds = followed.join().stream().map(follow -> follow.topicId().value()).toList();
            if (topicIds.isEmpty()) {
                return CompletableFuture.completedFuture(FollowedTopicsScreen.empty(page));
            }
            List<FilterRequest> published = List.of(
                    SearchRules.equalTo("status", TopicStatus.PUBLISHED.name()),
                    SearchRules.in("topicId", topicIds));
            CompletableFuture<List<TopicFacetCount>> facets = topics.facets(
                    SearchRules.of(published, SearchRules.ascending("nameFr"), 0, 1));
            CompletableFuture<SearchResponse<TopicCard>> cards = topics.cards(pageOf(published, request.categories(), page));
            return CompletableFuture.allOf(facets, cards).thenApply(_ -> FollowedTopicsScreen.of(
                    facets.join(),
                    cards.join(),
                    settings.join().language()));
        });
    }

    /** La page des sujets suivis, restreinte aux univers choisis (aucun : tous), par ordre alphabétique. */
    private static SearchRequest pageOf(List<FilterRequest> published, @Nullable List<TopicCategory> categories,
                                        PageRequest page) {
        List<FilterRequest> filters = new ArrayList<>(published);
        if (categories != null && !categories.isEmpty()) {
            filters.add(SearchRules.in("category", categories.stream().map(TopicCategory::name).toList()));
        }
        return SearchRules.of(filters, SearchRules.ascending("nameFr"), page);
    }
}
