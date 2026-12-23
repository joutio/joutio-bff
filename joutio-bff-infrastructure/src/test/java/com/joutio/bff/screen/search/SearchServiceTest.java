package com.joutio.bff.screen.search;

import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La recherche globale : sujets publiés chez theme, joueurs chez player, 12 au plus chacun. */
class SearchServiceTest {

    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerRows rows = mock(PlayerRows.class);
    private final SearchService search = new SearchService(players, topics, rows);

    @Test
    void the_text_searches_published_topics_and_players() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(topics.cards(any())).thenReturn(completedFuture(page(1, List.of(
                card("t1", TopicCategory.HISTORY, "Rome antique", null)))));
        when(players.suggestions("Rom", SearchScreen.LIMIT))
                .thenReturn(completedFuture(List.of(profile("ada", "Romane", false))));
        when(rows.of(List.of("ada"))).thenReturn(completedFuture(List.of()));

        SearchScreen screen = search.screen(ME, new SearchScreenRequest("Rom")).join();

        assertThat(screen.topics()).hasSize(1);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).cards(request.capture());
        assertThat(request.getValue().filters()).extracting(FilterRequest::property)
                .containsExactly("status");
        assertThat(request.getValue().query()).isEqualTo("Rom");
        assertThat(request.getValue().page().size()).isEqualTo(SearchScreen.LIMIT);
        verify(rows).of(List.of("ada"));
    }
}
