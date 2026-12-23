package com.joutio.bff.screen.profile;

import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.player.domain.exception.PlayerProfileProblems;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.activity;
import static com.joutio.bff.screen.ScreenFixtures.badges;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.duel;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.title;
import static com.joutio.bff.screen.ScreenFixtures.topicProgress;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mon profil, son édition et ses sujets joués, assemblés depuis player, progression, game et theme. */
class ProfileServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final GameReads games = mock(GameReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final MatchRows rows = mock(MatchRows.class);
    private final ProfileService profile = new ProfileService(players, progression, games, topics, rows,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(topics.cardsByIds(anyList())).thenReturn(completedFuture(List.of(
                card("t1", TopicCategory.HISTORY, "Histoire", null))));
    }

    @Test
    void the_profile_gathers_its_topics_in_one_batch_and_builds_the_donut() {
        when(players.profile(ME)).thenReturn(completedFuture(profile("me", "Mel", false)));
        when(players.popularity("me")).thenReturn(completedFuture(PlayerPopularity.none(new PlayerIdentifier("me"))));
        when(progression.duel(ME)).thenReturn(completedFuture(duel("me", 210, 220, 2, 6, 1, 3)));
        when(progression.activity(ME, TODAY, TODAY)).thenReturn(completedFuture(activity("me", 4, 4)));
        when(progression.playedTopics(eq(ME), any()))
                .thenReturn(completedFuture(page(1, List.of(topicProgress("me", "t1", 800, 7)))));
        when(progression.badges("me")).thenReturn(completedFuture(badges(4, false)));
        when(progression.titles(eq(ME), any()))
                .thenReturn(completedFuture(page(1, List.of(title("me", "t1", MasteryTier.BRONZE)))));
        when(games.history(eq("me"), any())).thenReturn(completedFuture(page(0, List.of())));
        when(rows.of(anyList(), eq(ME), any())).thenReturn(completedFuture(List.of()));

        ProfileScreen screen = profile.screen(ME).join();

        assertThat(screen.games()).isEqualTo(10);
        assertThat(screen.statistics().topics().segments()).hasSize(1);
        assertThat(screen.statistics().topics().otherGames()).isEqualTo(3);
        assertThat(screen.recentTitles()).hasSize(1);
        assertThat(screen.recentTitles().getFirst().topic()).isNotNull();
        verify(topics).cardsByIds(List.of("t1", "t1"));
    }

    @Test
    void editing_a_profile_not_yet_written_is_refused() {
        when(players.profile(ME)).thenReturn(completedFuture(null));

        assertThatThrownBy(() -> profile.edit(ME).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(PlayerProfileProblems.ProfileNotFoundProblem.class);
    }

    @Test
    void the_played_topics_are_named_and_carry_their_tier() {
        when(progression.playedTopics(eq(ME), any()))
                .thenReturn(completedFuture(page(1, List.of(topicProgress("me", "t1", 800, 7)))));

        var topicsPage = profile.playedTopics(ME, new PlayedTopicsScreenRequest(null, null)).join();

        PlayedTopicItem item = topicsPage.content().getFirst();
        assertThat(item.topic()).isNotNull();
        assertThat(item.games()).isEqualTo(7);
        assertThat(item.tier()).isEqualTo(MasteryTier.BRONZE);
    }
}
