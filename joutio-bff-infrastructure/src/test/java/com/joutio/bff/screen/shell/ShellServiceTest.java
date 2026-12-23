package com.joutio.bff.screen.shell;

import com.joutio.bff.screen.shared.ChallengeSearches;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.challenge;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ShellServiceTest {

    private final GameReads games = mock(GameReads.class);
    private final NotificationReads notifications = mock(NotificationReads.class);
    private final MatchmakingReads matchmaking = mock(MatchmakingReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final ShellService shell = new ShellService(notifications, matchmaking, games, players, topics);

    @BeforeEach
    void setUp() {
        when(notifications.inbox(ME)).thenReturn(completedFuture(new NotificationInbox(new PlayerIdentifier("me"), 2, 1)));
        when(matchmaking.rooms(ME)).thenReturn(completedFuture(List.of()));
        when(games.activeGames(ME)).thenReturn(completedFuture(List.of()));
        when(matchmaking.challenges(ChallengeSearches.received(ME, ScreenPages.of(0, 1))))
                .thenReturn(completedFuture(page(4, List.of(challenge("c1", "ada", "me", "t1", null, 1)))));
    }

    @Test
    void without_a_rematch_or_an_active_game_the_shell_reads_neither_players_nor_topics() {
        when(matchmaking.challenges(ChallengeSearches.latestRematch(ME))).thenReturn(completedFuture(page(0, List.of())));

        ShellScreen screen = shell.screen(ME).join();

        assertThat(screen).isEqualTo(new ShellScreen(2, 4, null, List.of()));
        verifyNoInteractions(players, topics);
    }

    @Test
    void a_received_rematch_reads_its_author_its_topic_and_the_player_language() {
        when(matchmaking.challenges(ChallengeSearches.latestRematch(ME)))
                .thenReturn(completedFuture(page(1, List.of(challenge("c2", "bob", "me", "t1", "g1", 1)))));
        when(players.profiles(List.of("bob"))).thenReturn(completedFuture(List.of(profile("bob", "Bob", false))));
        when(topics.cardsByIds(List.of("t1")))
                .thenReturn(completedFuture(List.of(card("t1", TopicCategory.HISTORY, "Histoire", null))));
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(
                new com.joutio.player.domain.identifier.PlayerIdentifier("me"))));

        ShellScreen screen = shell.screen(ME).join();

        assertThat(screen.incomingRematch()).isNotNull();
        assertThat(screen.incomingRematch().challenger().pseudonym()).isEqualTo("Bob");
        verify(players).settings(ME);
    }
}
