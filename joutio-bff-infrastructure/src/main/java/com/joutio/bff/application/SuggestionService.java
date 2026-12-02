package com.joutio.bff.application;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.TopicCardResponse;
import com.joutio.theme.domain.model.TopicCardsPage;
import com.joutio.theme.domain.model.TopicSort;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Recherche globale (palette ⌘K) : les sujets les plus populaires et les joueurs dont le pseudonyme correspond, en
 * ids ; le client compose chaque ligne avec ses ressources ({@code topic}, {@code profile}, {@code player-status}).
 */
@Service
public class SuggestionService {

    /** Les ids trouvés, sujets puis joueurs, dans l'ordre de pertinence de leur propriétaire. */
    public record Suggestions(List<String> topicIds, List<String> playerIds) {

        static final Suggestions NONE = new Suggestions(List.of(), List.of());
    }

    private final QueryGateway queryGateway;

    public SuggestionService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public CompletableFuture<Suggestions> suggest(String query, int limit) {
        if (query == null || query.isBlank()) {
            return CompletableFuture.completedFuture(Suggestions.NONE);
        }
        CompletableFuture<List<String>> topics = queryGateway.query(
                        new TopicQuery.GetTopicCardsPageQuery(query, null, null, TopicSort.POPULAR, 0, limit),
                        QueryResponseTypes.instanceOf(TopicCardsPage.class))
                .thenApply(page -> page.content().stream().map(TopicCardResponse::topicId).toList());
        CompletableFuture<List<String>> players = queryGateway.query(
                        new ProfileQuery.GetProfileSuggestionsQuery(query, limit),
                        QueryResponseTypes.multipleInstancesOf(ProfileResponse.class))
                .thenApply(profiles -> profiles.stream().map(ProfileResponse::userId).toList());
        return topics.thenCombine(players, Suggestions::new);
    }
}
