package com.joutio.bff.screen.player;

import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.exception.PlayerProfileProblems;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerPresenceStatus;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.duel;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.presence;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La fiche d'un joueur, vue par le lecteur : relation, présence, et leurs duels. */
class PlayerServiceTest {

    private static final UserIdentifier ADA = new UserIdentifier("ada");

    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final GameReads games = mock(GameReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final MatchRows rows = mock(MatchRows.class);
    private final PlayerService player = new PlayerService(players, progression, games, topics, rows);

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(players.presence("ada")).thenReturn(completedFuture(presence("ada", PlayerPresenceStatus.ONLINE)));
        when(progression.duel(ADA)).thenReturn(completedFuture(duel("ada", 230, 250, 4, 3, 0, 1)));
        when(players.follow(ME, "ada")).thenReturn(completedFuture(null));
        when(players.block("me", "ada")).thenReturn(completedFuture(null));
        when(games.headToHead(ME, "ada")).thenReturn(completedFuture(new HeadToHead(2, 1, 1, 0)));
        when(games.history(eq("me"), any())).thenReturn(completedFuture(page(0, List.of())));
        when(topics.cardsByIds(anyList())).thenReturn(completedFuture(List.of()));
        when(rows.of(anyList(), eq(ME), any())).thenReturn(completedFuture(List.of()));
    }

    @Test
    void the_sheet_shows_the_relation_the_presence_and_their_last_duels() {
        when(players.profile(ADA)).thenReturn(completedFuture(profile("ada", "Ada", false)));
        when(players.follow(ME, "ada")).thenReturn(completedFuture(new PlayerFollow(
                new PlayerIdentifier("me"), new PlayerIdentifier("ada"), true, NOW, 0)));

        PlayerScreen screen = player.screen(ME, "ada").join();

        assertThat(screen.following()).isTrue();
        assertThat(screen.blocked()).isFalse();
        assertThat(screen.presence()).isEqualTo(PlayerPresenceStatus.ONLINE);
        assertThat(screen.rating()).isEqualTo(230);
        assertThat(screen.headToHead().played()).isEqualTo(2);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(games).history(eq("me"), request.capture());
        assertThat(request.getValue().filters().getFirst().property()).isEqualTo("opponentId");
        assertThat(request.getValue().page().size()).isEqualTo(PlayerScreen.RECENT_GAMES);
    }

    @Test
    void a_player_without_profile_is_refused() {
        when(players.profile(ADA)).thenReturn(completedFuture(null));

        assertThatThrownBy(() -> player.screen(ME, "ada").join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(PlayerProfileProblems.ProfileNotFoundProblem.class);
    }
}
