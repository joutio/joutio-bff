package com.joutio.bff.screen.search;

import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lit la recherche globale : en parallèle la langue, les sujets chez theme et les joueurs chez player. */
@Service
public class SearchService {

    private final PlayerReads players;
    private final TopicReads topics;
    private final PlayerRows rows;

    public SearchService(PlayerReads players, TopicReads topics, PlayerRows rows) {
        this.players = players;
        this.topics = topics;
        this.rows = rows;
    }

    public CompletableFuture<SearchScreen> screen(UserIdentifier playerId, SearchScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<List<TopicCard>> found = topics.cards(topicsOf(request.q())).thenApply(SearchResponse::content);
        CompletableFuture<List<PlayerRowItem>> people = players.suggestions(request.q(), SearchScreen.LIMIT)
                .thenCompose(profiles -> rows.of(profiles.stream().map(profile -> profile.playerId().value()).toList()));
        return CompletableFuture.allOf(settings, found, people).thenApply(_ -> new SearchScreen(
                TopicItem.of(found.join(), settings.join().language()),
                people.join()));
    }

    /** Les sujets publiés dont un nom contient chaque mot de la saisie, les plus suivis d'abord. */
    private static SearchRequest topicsOf(String text) {
        return SearchRules.of(
                List.of(SearchRules.equalTo("status", TopicStatus.PUBLISHED.name())),
                SearchRules.descending("followers"),
                0,
                SearchScreen.LIMIT).withQuery(text);
    }
}
