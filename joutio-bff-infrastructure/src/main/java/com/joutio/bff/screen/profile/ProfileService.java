package com.joutio.bff.screen.profile;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TitleItem;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.exception.PlayerProfileProblems;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.TitleUnlock;
import com.joutio.progression.domain.query.TopicProgress;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit Mon profil, son édition et ses sujets joués. Mon profil part en parallèle chez player, progression et game, puis
 * lit en un lot les sujets et les lignes d'historique de ce qu'il a reçu.
 */
@Service
public class ProfileService {

    /** Les sujets les plus joués, pour le donut. */
    private static final SearchRequest MOST_PLAYED = SearchRules.of(
            List.of(), SearchRules.descending("games"), 0, TopicsDonut.SEGMENTS);
    /** Les derniers titres débloqués. */
    private static final SearchRequest RECENT_TITLES = SearchRules.of(
            List.of(), SearchRules.descending("unlockedAt"), 0, ProfileScreen.RECENT_TITLES);
    /** Les dernières parties. */
    private static final SearchRequest RECENT_GAMES = SearchRules.of(
            List.of(), SearchRules.descending("createdAt"), 0, ProfileScreen.RECENT_GAMES);

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final GameReads games;
    private final TopicReads topics;
    private final MatchRows rows;
    private final Clock clock;

    public ProfileService(PlayerReads players,
                          ProgressionReads progression,
                          GameReads games,
                          TopicReads topics,
                          MatchRows rows,
                          Clock clock) {
        this.players = players;
        this.progression = progression;
        this.games = games;
        this.topics = topics;
        this.rows = rows;
        this.clock = clock;
    }

    public CompletableFuture<ProfileScreen> screen(UserIdentifier playerId) {
        LocalDate today = LocalDate.now(clock);
        CompletableFuture<PlayerProfile> profile = players.profile(playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<PlayerPopularity> popularity = players.popularity(playerId.value());
        CompletableFuture<DuelProgress> duel = progression.duel(playerId);
        CompletableFuture<Activity> activity = progression.activity(playerId, today, today);
        CompletableFuture<SearchResponse<TopicProgress>> mostPlayed = progression.playedTopics(playerId, MOST_PLAYED);
        CompletableFuture<BadgeCollection> badges = progression.badges(playerId.value());
        CompletableFuture<SearchResponse<TitleUnlock>> titles = progression.titles(playerId, RECENT_TITLES);
        CompletableFuture<SearchResponse<Game>> recent = games.history(playerId.value(), RECENT_GAMES);
        CompletableFuture<?> firstReads = CompletableFuture.allOf(profile, settings, popularity, duel, activity,
                mostPlayed, badges, titles, recent);
        return firstReads.thenCompose(_ -> {
            Language language = settings.join().language();
            @Nullable EquippedTitle worn = profile.join() == null ? null : profile.join().equippedTitle();
            CompletableFuture<Map<String, TopicItem>> named = topics
                    .cardsByIds(topicIdsOf(mostPlayed.join().content(), titles.join().content(), worn))
                    .thenApply(cards -> TopicItem.byId(cards, language));
            CompletableFuture<List<MatchItem>> lines = rows.of(recent.join().content(), playerId, language);
            return named.thenCombine(lines, (byId, matches) -> ProfileScreen.of(
                    profile.join(),
                    EquippedTitleItem.of(worn, byId),
                    duel.join(),
                    popularity.join(),
                    activity.join(),
                    TopicsDonut.of(mostPlayed.join().content(), ProfileScreen.gamesOf(duel.join()), byId),
                    badges.join(),
                    titles.join().content().stream().map(unlock -> TitleItem.of(unlock, byId)).toList(),
                    matches));
        });
    }

    public CompletableFuture<ProfileEditScreen> edit(UserIdentifier playerId) {
        return players.profile(playerId).thenApply(profile -> {
            if (profile == null) {
                throw new PlayerProfileProblems.ProfileNotFoundProblem(new PlayerIdentifier(playerId.value()));
            }
            return ProfileEditScreen.of(profile);
        });
    }

    public CompletableFuture<SearchResponse<PlayedTopicItem>> playedTopics(UserIdentifier playerId,
                                                                          PlayedTopicsScreenRequest request) {
        SearchRequest search = SearchRules.of(List.of(), SearchRules.descending("games"),
                ScreenPages.of(request.page(), request.size()));
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<SearchResponse<TopicProgress>> page = progression.playedTopics(playerId, search);
        return CompletableFuture.allOf(settings, page).thenCompose(_ -> topics
                .cardsByIds(page.join().content().stream().map(progress -> progress.topicId().value()).toList())
                .thenApply(cards -> {
                    Map<String, TopicItem> byId = TopicItem.byId(cards, settings.join().language());
                    return page.join().map(progress -> PlayedTopicItem.of(progress, byId));
                }));
    }

    private static List<String> topicIdsOf(List<TopicProgress> mostPlayed, List<TitleUnlock> titles,
                                           @Nullable EquippedTitle worn) {
        List<String> ids = new ArrayList<>();
        mostPlayed.forEach(progress -> ids.add(progress.topicId().value()));
        titles.forEach(unlock -> ids.add(unlock.topicId().value()));
        if (worn != null) {
            ids.add(worn.topicId().value());
        }
        return ids;
    }
}
