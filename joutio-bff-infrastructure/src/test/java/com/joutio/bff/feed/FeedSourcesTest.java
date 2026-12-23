package com.joutio.bff.feed;

import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.ActivityDay;
import com.joutio.progression.domain.query.TitleUnlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.GameFixtures.reward;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.challenge;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Chaque mise à jour d'une requête vivante du joueur devient un signal, avec l'identifiant de ce qui a changé. */
class FeedSourcesTest {

    private final AccountReads accounts = mock(AccountReads.class);
    private final GameReads games = mock(GameReads.class);
    private final MatchmakingReads matchmaking = mock(MatchmakingReads.class);
    private final NotificationReads notifications = mock(NotificationReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final FeedSources sources = new FeedSources(accounts, games, matchmaking, notifications, players, progression,
            topics);

    @BeforeEach
    void setUp() {
        when(accounts.watchAccount(ME)).thenReturn(Flux.empty());
        when(notifications.watchPreferences(ME)).thenReturn(Flux.empty());
        when(matchmaking.watchChallenges(ME)).thenReturn(Flux.empty());
        when(matchmaking.watchRooms(ME)).thenReturn(Flux.empty());
        when(notifications.watchInbox(ME)).thenReturn(Flux.empty());
        when(players.watchProfile(ME)).thenReturn(Flux.empty());
        when(players.watchSettings(ME)).thenReturn(Flux.empty());
        when(players.watchFollowedTopics(ME)).thenReturn(Flux.empty());
        when(progression.watchDuel(ME)).thenReturn(Flux.empty());
        when(progression.watchActivity(ME)).thenReturn(Flux.empty());
        when(games.watchGames(ME)).thenReturn(Flux.empty());
        when(progression.watchGameRewards(ME)).thenReturn(Flux.empty());
        when(progression.watchBadges(ME)).thenReturn(Flux.empty());
        when(progression.watchTitles(ME)).thenReturn(Flux.empty());
        when(players.watchLocker(ME)).thenReturn(Flux.empty());
        when(players.watchFollows(ME)).thenReturn(Flux.empty());
        when(players.watchBlocks(ME)).thenReturn(Flux.empty());
        when(topics.watchWorkshop(ME)).thenReturn(Flux.empty());
    }

    @Test
    void a_changed_topic_of_the_workshop_is_signalled_with_the_topic() {
        when(topics.watchWorkshop(ME)).thenReturn(Flux.just(
                new com.joutio.theme.domain.identifier.TopicIdentifier("t1")));

        assertThat(sources.signals(ME).collectList().block()).containsExactly(FeedSignal.of(FeedType.WORKSHOP, "t1"));
    }

    @Test
    void a_changed_challenge_room_or_followed_topic_is_signalled_with_its_identifier() {
        when(matchmaking.watchChallenges(ME)).thenReturn(Flux.just(challenge("c1", "ada", "me", "t1", null, 1)));
        when(matchmaking.watchRooms(ME)).thenReturn(Flux.just(
                room("r1", RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS, "t1", "ada", "me")));
        when(players.watchFollowedTopics(ME)).thenReturn(Flux.just(new PlayerTopicFollow(
                new PlayerIdentifier("me"), new TopicIdentifier("t9"), true, Instant.EPOCH, 0)));

        assertThat(sources.signals(ME).collectList().block()).containsExactlyInAnyOrder(
                FeedSignal.of(FeedType.CHALLENGES, "c1"),
                FeedSignal.of(FeedType.ROOMS, "r1"),
                FeedSignal.of(FeedType.FOLLOWED_TOPICS, "t9"));
    }

    @Test
    void a_game_that_starts_or_ends_and_a_counted_reward_are_signalled_with_the_game() {
        when(games.watchGames(ME)).thenReturn(Flux.just(game("g1", GameStatus.FINISHED)));
        when(progression.watchGameRewards(ME)).thenReturn(Flux.just(reward("me", "g1", 120, 210, 10)));

        assertThat(sources.signals(ME).collectList().block()).containsExactlyInAnyOrder(
                FeedSignal.of(FeedType.GAMES, "g1"),
                FeedSignal.of(FeedType.GAME_REWARD, "g1"));
    }

    @Test
    void a_changed_day_of_activity_is_a_progression_signal() {
        when(progression.watchActivity(ME)).thenReturn(Flux.just(new ActivityDay(LocalDate.of(2026, 12, 22), 3)));

        assertThat(sources.signals(ME).collectList().block()).containsExactly(FeedSignal.of(FeedType.PROGRESSION));
    }

    @Test
    void a_new_title_and_a_changed_locker_are_signalled() {
        when(progression.watchTitles(ME)).thenReturn(Flux.just(new TitleUnlock(
                new com.joutio.progression.domain.identifier.PlayerIdentifier("me"),
                new com.joutio.progression.domain.identifier.TopicIdentifier("t1"),
                MasteryTier.BRONZE,
                Instant.EPOCH)));
        when(players.watchLocker(ME)).thenReturn(Flux.just(PlayerLocker.empty(new PlayerIdentifier("me"))));

        assertThat(sources.signals(ME).collectList().block()).containsExactlyInAnyOrder(
                FeedSignal.of(FeedType.PROGRESSION),
                FeedSignal.of(FeedType.LOCKER));
    }

    @Test
    void a_follow_or_a_block_is_signalled_with_the_other_player_whichever_side_the_player_is_on() {
        when(players.watchFollows(ME)).thenReturn(Flux.just(
                new PlayerFollow(new PlayerIdentifier("me"), new PlayerIdentifier("ada"), true, Instant.EPOCH, 0),
                new PlayerFollow(new PlayerIdentifier("bob"), new PlayerIdentifier("me"), true, Instant.EPOCH, 0)));
        when(players.watchBlocks(ME)).thenReturn(Flux.just(
                new PlayerBlock(new PlayerIdentifier("eve"), new PlayerIdentifier("me"), true, Instant.EPOCH, 0)));

        assertThat(sources.signals(ME).collectList().block()).containsExactlyInAnyOrder(
                FeedSignal.of(FeedType.FOLLOWS, "ada"),
                FeedSignal.of(FeedType.FOLLOWS, "bob"),
                FeedSignal.of(FeedType.BLOCKS, "eve"));
    }

    @Test
    void a_changed_account_and_changed_notification_preferences_are_signalled() {
        when(accounts.watchAccount(ME)).thenReturn(Flux.just(account()));
        when(notifications.watchPreferences(ME)).thenReturn(Flux.just(
                NotificationPreferences.initial(new com.joutio.notification.domain.identifier.PlayerIdentifier("me"))));

        assertThat(sources.signals(ME).collectList().block()).containsExactlyInAnyOrder(
                FeedSignal.of(FeedType.ACCOUNT),
                FeedSignal.of(FeedType.SETTINGS));
    }

    @Test
    void a_source_that_loses_its_providers_reopens_without_cutting_the_others() {
        AtomicInteger subscriptions = new AtomicInteger();
        when(players.watchProfile(ME)).thenReturn(Flux.defer(() -> {
            if (subscriptions.incrementAndGet() == 1) {
                return Flux.error(new IllegalStateException("no providers"));
            }
            return Flux.just(profile("me", "Mel", false));
        }));

        assertThat(sources.signals(ME).collectList().block(Duration.ofSeconds(5)))
                .containsExactly(FeedSignal.of(FeedType.PROFILE));
        assertThat(subscriptions).hasValue(2);
    }

    private static UserAccount account() {
        return new UserAccount(ME, new EmailAddress("me@joutio.dev"), Set.of(), Instant.EPOCH, AccountStatus.ACTIVE,
                null, null, null, null, null, 0);
    }
}
