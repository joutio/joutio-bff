package com.joutio.bff.screen.topic;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.LeaderboardRows;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.LeaderboardReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.TitleUnlock;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicPopularity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lit la fiche d'un sujet : tout en parallèle chez theme, player, progression, game et leaderboard, puis les lignes
 * (joueurs du classement, parties). Un sujet absent ou non publié est refusé ({@code urn:joutio:topic:notFound}).
 */
@Service
public class TopicService {

    private final TopicReads topics;
    private final PlayerReads players;
    private final ProgressionReads progression;
    private final GameReads games;
    private final LeaderboardReads leaderboards;
    private final LeaderboardRows leaderboardRows;
    private final MatchRows matchRows;

    public TopicService(TopicReads topics, PlayerReads players, ProgressionReads progression, GameReads games,
                        LeaderboardReads leaderboards, LeaderboardRows leaderboardRows, MatchRows matchRows) {
        this.topics = topics;
        this.players = players;
        this.progression = progression;
        this.games = games;
        this.leaderboards = leaderboards;
        this.leaderboardRows = leaderboardRows;
        this.matchRows = matchRows;
    }

    public CompletableFuture<TopicScreen> screen(UserIdentifier playerId, String topicId) {
        CompletableFuture<Topic> topic = topics.topic(topicId);
        CompletableFuture<TopicPopularity> popularity = topics.popularity(topicId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<PlayerTopicFollow> follow = players.topicFollow(playerId, topicId);
        CompletableFuture<PlayerLocker> locker = players.locker(playerId);
        CompletableFuture<TopicProgress> progress = progression.topicProgress(playerId, topicId);
        CompletableFuture<SearchResponse<TitleUnlock>> unlocks = progression.titles(playerId, SearchRules.of(
                List.of(SearchRules.equalTo("topicId", topicId)),
                SearchRules.descending("unlockedAt"),
                0,
                MasteryTier.values().length));
        CompletableFuture<Integer> played = games.completion(playerId, topicId);
        CompletableFuture<SearchResponse<Game>> recent = games.history(playerId.value(), SearchRules.of(
                List.of(SearchRules.equalTo("topicId", topicId)),
                SearchRules.descending("createdAt"),
                0,
                TopicScreen.RECENT_GAMES));
        CompletableFuture<SearchResponse<LeaderboardRank>> top = leaderboards.page(topicId,
                LeaderboardPeriod.allTime(), LeaderboardScope.WORLD, playerId, 0, TopicScreen.LEADERBOARD);
        CompletableFuture<Optional<LeaderboardRank>> rank = leaderboards.rank(topicId,
                LeaderboardPeriod.allTime(), LeaderboardScope.WORLD, playerId);
        return CompletableFuture.allOf(topic, settings, top, rank, recent).thenCompose(_ -> {
            Topic found = topic.join();
            if (found == null || found.status() != TopicStatus.PUBLISHED) {
                throw new TopicProblems.TopicNotFoundProblem(topicId);
            }
            Language language = settings.join().language();
            CompletableFuture<List<LeaderboardRowItem>> leaderboard = leaderboardRows.of(top.join().content());
            CompletableFuture<List<LeaderboardRowItem>> me = leaderboardRows.of(rank.join().stream().toList());
            CompletableFuture<List<MatchItem>> matches = matchRows.of(recent.join().content(), playerId, language);
            return CompletableFuture.allOf(popularity, follow, locker, progress, unlocks, played, leaderboard, me,
                    matches).thenApply(_ -> TopicScreen.of(new TopicScreen.Parts(
                    playerId.value(),
                    language,
                    found,
                    popularity.join(),
                    follow.join(),
                    progress.join(),
                    played.join(),
                    unlocks.join().content(),
                    locker.join().title(),
                    leaderboard.join(),
                    me.join().stream().findFirst().orElse(null),
                    matches.join())));
        });
    }
}
