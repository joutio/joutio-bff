package com.joutio.bff.screen.leaderboard;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.LeaderboardRows;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.LeaderboardReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lit Tous les classements : le sujet, le pays du joueur (option « Pays »), la page et le rang du joueur chez
 * leaderboard, qui juge la portée, puis les profils des lignes. Le mois courant est celui des classements mensuels,
 * en UTC.
 */
@Service
public class LeaderboardService {

    private final TopicReads topics;
    private final PlayerReads players;
    private final LeaderboardReads leaderboards;
    private final LeaderboardRows rows;
    private final Clock clock;

    public LeaderboardService(TopicReads topics, PlayerReads players, LeaderboardReads leaderboards,
                              LeaderboardRows rows, Clock clock) {
        this.topics = topics;
        this.players = players;
        this.leaderboards = leaderboards;
        this.rows = rows;
        this.clock = clock;
    }

    public CompletableFuture<LeaderboardScreen> screen(UserIdentifier playerId, String topicId,
                                                       LeaderboardScreenRequest request) {
        LeaderboardHorizon horizon = Objects.requireNonNullElse(request.period(), LeaderboardHorizon.ALL_TIME);
        LeaderboardScope scope = Objects.requireNonNullElse(request.scope(), LeaderboardScope.WORLD);
        YearMonth month = monthOf(horizon, request.month());
        LeaderboardPeriod period = month == null ? LeaderboardPeriod.allTime() : LeaderboardPeriod.of(month);
        PageRequest page = ScreenPages.of(request.page(), request.size());
        CompletableFuture<TopicCard> topic = topics.card(topicId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<PlayerProfile> profile = players.profile(playerId);
        CompletableFuture<SearchResponse<LeaderboardRank>> ranks =
                leaderboards.page(topicId, period, scope, playerId, page.number(), page.size());
        CompletableFuture<Optional<LeaderboardRank>> rank = leaderboards.rank(topicId, period, scope, playerId);
        return CompletableFuture.allOf(ranks, rank).thenCompose(_ -> {
            CompletableFuture<List<LeaderboardRowItem>> lines = rows.of(ranks.join().content());
            CompletableFuture<List<LeaderboardRowItem>> me = rows.of(rank.join().stream().toList());
            return CompletableFuture.allOf(topic, settings, profile, lines, me).thenApply(_ -> new LeaderboardScreen(
                    TopicItem.of(topic.join(), settings.join().language()),
                    horizon,
                    month,
                    scope,
                    countryOf(profile.join()),
                    ScreenPages.withContent(ranks.join(), lines.join()),
                    me.join().stream().findFirst().orElse(null)));
        });
    }

    /** Le pays déclaré du joueur ; aucun sans profil ou sans pays. */
    private static @Nullable String countryOf(@Nullable PlayerProfile profile) {
        return profile == null || profile.country() == null ? null : profile.country().value();
    }

    /** Le mois d'un classement mensuel : celui demandé, sinon le mois courant (UTC) ; aucun depuis toujours. */
    private @Nullable YearMonth monthOf(LeaderboardHorizon horizon, @Nullable String requested) {
        if (horizon == LeaderboardHorizon.ALL_TIME) {
            return null;
        }
        if (requested != null) {
            return YearMonth.parse(requested);
        }
        return YearMonth.now(clock.withZone(ZoneOffset.UTC));
    }
}
