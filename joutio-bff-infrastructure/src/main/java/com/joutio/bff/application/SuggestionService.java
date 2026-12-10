package com.joutio.bff.application;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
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

    private final SearchContents contents;

    public SuggestionService(QueryGateway queryGateway, SearchContents contents) {
        this.queryGateway = queryGateway;
        this.contents = contents;
    }

    public CompletableFuture<Suggestions> suggest(String query, int limit) {
        if (query == null || query.isBlank()) {
            return CompletableFuture.completedFuture(Suggestions.NONE);
        }
        SearchRequest request = Searches.of(
                List.of(
                        Searches.equalTo("status", TopicStatus.PUBLISHED.name()),
                        Searches.contains("searchText", SearchText.of(query).value())),
                Searches.descending("followers"),
                0,
                limit);
        CompletableFuture<List<String>> topics = queryGateway.query(
                        new TopicQuery.SearchTopicCardsQuery(request),
                        QueryResponseTypes.searchResponseOf(TopicCard.class))
                .thenApply(page -> contents.of(page, TopicCard.class)
                        .stream()
                        .map(card -> card.topicId().value())
                        .toList());
        CompletableFuture<List<String>> players = queryGateway.query(
                        new ProfileQuery.GetProfileSuggestionsQuery(query, limit),
                        QueryResponseTypes.multipleInstancesOf(PlayerProfile.class))
                .thenApply(profiles -> profiles.stream().map(profile -> profile.playerId().value()).toList());
        return topics.thenCombine(players, Suggestions::new);
    }
}
