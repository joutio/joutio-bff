package com.joutio.bff.screen.topic;

import com.joutio.bff.screen.shared.LeaderboardRows;
import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.LeaderboardReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.locker;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.rank;
import static com.joutio.bff.screen.ScreenFixtures.topic;
import static com.joutio.bff.screen.ScreenFixtures.topicProgress;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** La fiche d'un sujet lue chez les services ; un sujet non publié est introuvable. */
class TopicServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final GameReads games = mock(GameReads.class);
    private final LeaderboardReads leaderboards = mock(LeaderboardReads.class);
    private final LeaderboardRows leaderboardRows = mock(LeaderboardRows.class);
    private final MatchRows matchRows = mock(MatchRows.class);
    private final TopicService service = new TopicService(topics, players, progression, games, leaderboards,
            leaderboardRows, matchRows);

    @BeforeEach
    void reads() {
        when(topics.popularity("t1")).thenReturn(completedFuture(null));
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(players.topicFollow(ME, "t1")).thenReturn(completedFuture(null));
        when(players.locker(ME)).thenReturn(completedFuture(locker("me", null, null)));
        when(progression.topicProgress(ME, "t1")).thenReturn(completedFuture(topicProgress("me", "t1", 0, 0)));
        when(progression.titles(eq(ME), any())).thenReturn(completedFuture(page(0, List.of())));
        when(games.completion(ME, "t1")).thenReturn(completedFuture(0));
        when(games.history(eq("me"), any())).thenReturn(completedFuture(page(0, List.of())));
        when(leaderboards.page(eq("t1"), any(), any(), eq(ME), anyInt(), anyInt())).thenReturn(completedFuture(page(1, List.of(rank("t1", "ada", 900, 1)))));
        when(leaderboards.rank(eq("t1"), any(), any(), eq(ME))).thenReturn(completedFuture(Optional.empty()));
        when(leaderboardRows.of(any())).thenReturn(completedFuture(List.of()));
        when(matchRows.of(any(), any(), any())).thenReturn(completedFuture(List.of()));
    }

    @Test
    void a_published_topic_is_shown() {
        when(topics.topic("t1")).thenReturn(completedFuture(topic("t1", TopicStatus.PUBLISHED, "Rome", "ada")));

        TopicScreen screen = service.screen(ME, "t1").join();

        assertThat(screen.topicId()).isEqualTo("t1");
        assertThat(screen.me()).isNull();
    }

    @Test
    void a_draft_or_unknown_topic_is_not_found() {
        when(topics.topic(anyString())).thenReturn(completedFuture(topic("t1", TopicStatus.DRAFT, "Rome", "ada")));

        assertThatThrownBy(() -> service.screen(ME, "t1").join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(TopicProblems.TopicNotFoundProblem.class);
    }
}
