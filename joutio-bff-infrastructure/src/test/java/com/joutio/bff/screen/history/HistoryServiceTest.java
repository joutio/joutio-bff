package com.joutio.bff.screen.history;

import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Toutes les parties : les filtres et le tri vont jusqu'à game, et l'en-tête nomme ce qui est filtré. */
class HistoryServiceTest {

    private final GameReads games = mock(GameReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final MatchRows rows = mock(MatchRows.class);
    private final HistoryService history = new HistoryService(games, players, topics, rows);

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(games.history(eq("me"), any())).thenReturn(completedFuture(page(0, List.of())));
        when(rows.of(anyList(), eq(ME), any())).thenReturn(completedFuture(List.of()));
        when(players.profiles(anyList())).thenReturn(completedFuture(List.of()));
        when(topics.cardsByIds(anyList())).thenReturn(completedFuture(List.of()));
    }

    @Test
    void the_filters_and_the_sort_reach_game() {
        history.screen(ME, new HistoryScreenRequest("ada", "t1", null, GameOutcome.WIN, HistorySort.SCORE, 1, 10))
                .join();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(games).history(eq("me"), request.capture());
        assertThat(request.getValue().filters()).extracting(FilterRequest::property)
                .containsExactly("topicId", "opponentId", "outcome");
        assertThat(request.getValue().sorts().getFirst().property()).isEqualTo("score");
        assertThat(request.getValue().page().number()).isEqualTo(1);
    }

    @Test
    void the_header_names_the_filtered_opponent_and_topic() {
        when(players.profiles(List.of("ada"))).thenReturn(completedFuture(List.of(profile("ada", "Ada", false))));
        when(topics.cardsByIds(List.of("t1")))
                .thenReturn(completedFuture(List.of(card("t1", TopicCategory.HISTORY, "Histoire", null))));

        HistoryScreen screen = history.screen(ME,
                new HistoryScreenRequest("ada", "t1", null, null, null, null, null)).join();

        assertThat(screen.opponent()).isNotNull();
        assertThat(screen.opponent().pseudonym()).isEqualTo("Ada");
        assertThat(screen.topic()).isNotNull();
    }

    @Test
    void without_filters_the_most_recent_games_come_first_and_nothing_is_named() {
        HistoryScreen screen = history.screen(ME,
                new HistoryScreenRequest(null, null, null, null, null, null, null)).join();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(games).history(eq("me"), request.capture());
        assertThat(request.getValue().filters()).isEmpty();
        assertThat(request.getValue().sorts().getFirst().property()).isEqualTo("createdAt");
        assertThat(screen.opponent()).isNull();
        assertThat(screen.topic()).isNull();
    }
}
