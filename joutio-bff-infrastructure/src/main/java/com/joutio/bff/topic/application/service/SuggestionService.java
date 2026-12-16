package com.joutio.bff.topic.application.service;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.topic.domain.model.SuggestTopicsAndPlayersQuery;
import com.joutio.bff.topic.application.port.in.SuggestTopicsAndPlayersUseCase;
import com.joutio.bff.topic.application.port.out.PlayerReadPort;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.bff.topic.domain.query.Suggestions;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.model.TopicStatus;
import org.jmolecules.ddd.annotation.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Recherche globale (palette ⌘K) : sujets publiés les plus suivis (theme) et pseudonymes (player), lus en parallèle. */
@Service
public class SuggestionService implements SuggestTopicsAndPlayersUseCase {

    private final TopicReadPort topics;
    private final PlayerReadPort players;

    public SuggestionService(TopicReadPort topics, PlayerReadPort players) {
        this.topics = topics;
        this.players = players;
    }

    @Override
    public CompletableFuture<Suggestions> suggest(SuggestTopicsAndPlayersQuery query) {
        String text = query.text();
        int limit = query.limit();
        SearchRequest request = SearchRules.of(
                List.of(
                        SearchRules.equalTo("status", TopicStatus.PUBLISHED.name()),
                        SearchRules.contains("searchText", SearchText.of(text).value())),
                SearchRules.descending("followers"),
                0,
                limit);
        CompletableFuture<List<String>> topicIds = topics.topicCards(request)
                .thenApply(page -> page.content().stream().map(card -> card.topicId().value()).toList());
        CompletableFuture<List<String>> playerIds = players.suggestions(text, limit)
                .thenApply(profiles -> profiles.stream().map(profile -> profile.playerId().value()).toList());
        return topicIds.thenCombine(playerIds, Suggestions::new);
    }
}
