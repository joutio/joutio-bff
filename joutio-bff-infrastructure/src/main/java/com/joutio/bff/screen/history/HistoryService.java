package com.joutio.bff.screen.history;

import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lit Toutes les parties : la langue du joueur, la page filtrée chez game, puis ses lignes ; en parallèle, l'adversaire
 * et le sujet filtrés.
 */
@Service
public class HistoryService {

    private final GameReads games;
    private final PlayerReads players;
    private final TopicReads topics;
    private final MatchRows rows;

    public HistoryService(GameReads games, PlayerReads players, TopicReads topics, MatchRows rows) {
        this.games = games;
        this.players = players;
        this.topics = topics;
        this.rows = rows;
    }

    public CompletableFuture<HistoryScreen> screen(UserIdentifier playerId, HistoryScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<SearchResponse<Game>> page = games.history(playerId.value(), HistorySearch.of(request));
        CompletableFuture<List<PlayerProfile>> opponent = players.profiles(idsOf(request.opponentId()));
        CompletableFuture<List<TopicCard>> topic = topics.cardsByIds(idsOf(request.topicId()));
        return CompletableFuture.allOf(settings, page).thenCompose(_ -> {
            Language language = settings.join().language();
            CompletableFuture<List<MatchItem>> matches = rows.of(page.join().content(), playerId, language);
            return CompletableFuture.allOf(matches, opponent, topic).thenApply(_ -> new HistoryScreen(
                    ScreenPages.withContent(page.join(), matches.join()),
                    opponent.join().stream().map(PlayerCard::of).findFirst().orElse(null),
                    topic.join().stream().map(card -> TopicItem.of(card, language)).findFirst().orElse(null)));
        });
    }

    private static List<String> idsOf(@Nullable String id) {
        if (id == null) {
            return List.of();
        }
        return List.of(id);
    }
}
