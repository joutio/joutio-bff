package com.joutio.bff.feed;

import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Les signaux du fil d'un joueur : chaque requête d'abonnement chez un service devient un signal par mise à jour. Une
 * source qui perd ses fournisseurs se rouvre seule, à délais croissants, sans couper les autres.
 */
@Component
public class FeedSources {

    private final AccountReads accounts;
    private final GameReads games;
    private final MatchmakingReads matchmaking;
    private final NotificationReads notifications;
    private final PlayerReads players;
    private final ProgressionReads progression;
    private final TopicReads topics;

    public FeedSources(AccountReads accounts, GameReads games, MatchmakingReads matchmaking,
                       NotificationReads notifications, PlayerReads players, ProgressionReads progression,
                       TopicReads topics) {
        this.accounts = accounts;
        this.games = games;
        this.matchmaking = matchmaking;
        this.notifications = notifications;
        this.players = players;
        this.progression = progression;
        this.topics = topics;
    }

    public Flux<FeedSignal> signals(UserIdentifier playerId) {
        return Flux.merge(List.of(
                reopened(FeedType.ACCOUNT, accounts.watchAccount(playerId)
                        .map(_ -> FeedSignal.of(FeedType.ACCOUNT))),
                reopened(FeedType.CHALLENGES, matchmaking.watchChallenges(playerId)
                        .map(challenge -> FeedSignal.of(FeedType.CHALLENGES, challenge.challengeId().value()))),
                reopened(FeedType.ROOMS, matchmaking.watchRooms(playerId)
                        .map(room -> FeedSignal.of(FeedType.ROOMS, room.roomId().value()))),
                reopened(FeedType.NOTIFICATIONS, notifications.watchInbox(playerId)
                        .map(_ -> FeedSignal.of(FeedType.NOTIFICATIONS))),
                reopened(FeedType.PROFILE, players.watchProfile(playerId)
                        .map(_ -> FeedSignal.of(FeedType.PROFILE))),
                reopened(FeedType.SETTINGS, players.watchSettings(playerId)
                        .map(_ -> FeedSignal.of(FeedType.SETTINGS))),
                reopened(FeedType.SETTINGS, notifications.watchPreferences(playerId)
                        .map(_ -> FeedSignal.of(FeedType.SETTINGS))),
                reopened(FeedType.PROGRESSION, progression.watchDuel(playerId)
                        .map(_ -> FeedSignal.of(FeedType.PROGRESSION))),
                reopened(FeedType.PROGRESSION, progression.watchActivity(playerId)
                        .map(_ -> FeedSignal.of(FeedType.PROGRESSION))),
                reopened(FeedType.PROGRESSION, progression.watchBadges(playerId)
                        .map(_ -> FeedSignal.of(FeedType.PROGRESSION))),
                reopened(FeedType.PROGRESSION, progression.watchTitles(playerId)
                        .map(_ -> FeedSignal.of(FeedType.PROGRESSION))),
                reopened(FeedType.LOCKER, players.watchLocker(playerId)
                        .map(_ -> FeedSignal.of(FeedType.LOCKER))),
                reopened(FeedType.FOLLOWS, players.watchFollows(playerId)
                        .map(follow -> FeedSignal.of(FeedType.FOLLOWS,
                                otherOf(playerId, follow.followerId(), follow.followedId())))),
                reopened(FeedType.BLOCKS, players.watchBlocks(playerId)
                        .map(block -> FeedSignal.of(FeedType.BLOCKS,
                                otherOf(playerId, block.blockerId(), block.blockedId())))),
                reopened(FeedType.FOLLOWED_TOPICS, players.watchFollowedTopics(playerId)
                        .map(follow -> FeedSignal.of(FeedType.FOLLOWED_TOPICS, follow.topicId().value()))),
                reopened(FeedType.GAMES, games.watchGames(playerId)
                        .map(game -> FeedSignal.of(FeedType.GAMES, game.gameId().value()))),
                reopened(FeedType.GAME_REWARD, progression.watchGameRewards(playerId)
                        .map(reward -> FeedSignal.of(FeedType.GAME_REWARD, reward.gameId().value()))),
                reopened(FeedType.WORKSHOP, topics.watchWorkshop(playerId)
                        .map(topicId -> FeedSignal.of(FeedType.WORKSHOP, topicId.value())))));
    }

    /** L'autre joueur d'une relation entre deux joueurs dont le joueur du fil est l'un. */
    private static String otherOf(UserIdentifier playerId, PlayerIdentifier first, PlayerIdentifier second) {
        if (first.value().equals(playerId.value())) {
            return second.value();
        }
        return first.value();
    }

    private static Flux<FeedSignal> reopened(FeedType type, Flux<FeedSignal> source) {
        return Reopening.of(type.name(), source);
    }
}
