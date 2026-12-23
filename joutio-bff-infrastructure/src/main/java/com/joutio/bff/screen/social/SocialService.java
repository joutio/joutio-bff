package com.joutio.bff.screen.social;

import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerPopularity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Lit le Social : en parallèle la popularité du joueur et la page des suivis de l'onglet chez player, puis les lignes
 * des joueurs de la page.
 */
@Service
public class SocialService {

    private final PlayerReads players;
    private final PlayerRows rows;

    public SocialService(PlayerReads players, PlayerRows rows) {
        this.players = players;
        this.rows = rows;
    }

    public CompletableFuture<SocialScreen> screen(UserIdentifier playerId, SocialScreenRequest request) {
        SocialTab tab = Objects.requireNonNullElse(request.tab(), SocialTab.FOLLOWING);
        CompletableFuture<PlayerPopularity> popularity = players.popularity(playerId.value());
        CompletableFuture<SearchResponse<PlayerFollow>> page = players.follows(searchOf(playerId, tab, request));
        CompletableFuture<List<PlayerRowItem>> lines = page.thenCompose(follows -> rows.of(follows.content().stream()
                .map(follow -> otherOf(follow, tab))
                .toList()));
        return CompletableFuture.allOf(popularity, lines).thenApply(_ -> new SocialScreen(
                popularity.join().following(),
                popularity.join().followers(),
                tab,
                ScreenPages.withContent(page.join(), lines.join())));
    }

    /** Les suivis en cours du joueur dans le sens de l'onglet, les plus récents d'abord. */
    private static SearchRequest searchOf(UserIdentifier playerId, SocialTab tab, SocialScreenRequest request) {
        String property = switch (tab) {
            case FOLLOWING -> "followerId";
            case FOLLOWERS -> "followedId";
        };
        return SearchRules.of(
                List.of(SearchRules.equalTo(property, playerId.value())),
                SearchRules.descending("changedAt"),
                ScreenPages.of(request.page(), request.size()));
    }

    /** L'autre joueur du suivi : le suivi dans les abonnements, le suiveur dans les abonnés. */
    private static String otherOf(PlayerFollow follow, SocialTab tab) {
        return switch (tab) {
            case FOLLOWING -> follow.followedId().value();
            case FOLLOWERS -> follow.followerId().value();
        };
    }
}
