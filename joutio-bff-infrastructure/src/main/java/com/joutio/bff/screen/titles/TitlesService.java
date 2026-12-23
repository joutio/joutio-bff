package com.joutio.bff.screen.titles;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TitleItem;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.TitleUnlock;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Lit Tous les titres : en parallèle la langue, le casier (titre porté) et la page des titres chez progression, puis
 * leurs sujets en un lot.
 */
@Service
public class TitlesService {

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final TopicReads topics;

    public TitlesService(PlayerReads players, ProgressionReads progression, TopicReads topics) {
        this.players = players;
        this.progression = progression;
        this.topics = topics;
    }

    public CompletableFuture<TitlesScreen> screen(UserIdentifier playerId, TitlesScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<PlayerLocker> locker = players.locker(playerId);
        CompletableFuture<SearchResponse<TitleUnlock>> page = progression.titles(playerId, searchOf(request));
        return CompletableFuture.allOf(settings, locker, page).thenCompose(_ -> {
            EquippedTitle worn = locker.join().title();
            List<String> topicIds = new ArrayList<>(page.join().content().stream()
                    .map(unlock -> unlock.topicId().value())
                    .toList());
            if (worn != null) {
                topicIds.add(worn.topicId().value());
            }
            return topics.cardsByIds(topicIds).thenApply(cards -> {
                Map<String, TopicItem> byId = TopicItem.byId(cards, settings.join().language());
                return new TitlesScreen(
                        EquippedTitleItem.of(worn, byId),
                        page.join().map(unlock -> TitleItem.of(unlock, byId)));
            });
        });
    }

    private static SearchRequest searchOf(TitlesScreenRequest request) {
        List<FilterRequest> filters = new ArrayList<>();
        if (request.tier() != null) {
            filters.add(SearchRules.equalTo("tier", request.tier().name()));
        }
        SortRequest order = switch (Objects.requireNonNullElse(request.sort(), TitleSort.RECENT)) {
            case RECENT -> SearchRules.descending("unlockedAt");
            case OLDEST -> SearchRules.ascending("unlockedAt");
        };
        return SearchRules.of(filters, order, ScreenPages.of(request.page(), request.size()));
    }
}
