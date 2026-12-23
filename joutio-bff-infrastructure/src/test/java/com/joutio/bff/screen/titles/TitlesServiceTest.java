package com.joutio.bff.screen.titles;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.locker;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.title;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tous les titres : la page vient de progression, le titre porté du casier, les sujets en un lot. */
class TitlesServiceTest {

    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final TitlesService titles = new TitlesService(players, progression, topics);

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(topics.cardsByIds(anyList())).thenReturn(completedFuture(List.of(
                card("t1", TopicCategory.HISTORY, "Histoire", null),
                card("t2", TopicCategory.SCIENCE, "Sciences", null))));
    }

    @Test
    void the_tier_filter_and_the_oldest_first_sort_reach_progression() {
        when(players.locker(ME)).thenReturn(completedFuture(locker("me", null, null)));
        when(progression.titles(eq(ME), any())).thenReturn(completedFuture(page(0, List.of())));

        titles.screen(ME, new TitlesScreenRequest(MasteryTier.OR, TitleSort.OLDEST, null, null)).join();

        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(progression).titles(eq(ME), request.capture());
        assertThat(request.getValue().filters().getFirst().property()).isEqualTo("tier");
        assertThat(request.getValue().filters().getFirst().value()).isEqualTo("OR");
        assertThat(request.getValue().sorts().getFirst().property()).isEqualTo("unlockedAt");
        assertThat(request.getValue().sorts().getFirst().direction().name()).isEqualTo("ASC");
    }

    @Test
    void the_worn_title_and_each_unlocked_title_are_named_with_their_topic() {
        EquippedTitle worn = new EquippedTitle(new TopicIdentifier("t2"), new TitleTier("BRONZE"));
        when(players.locker(ME)).thenReturn(completedFuture(locker("me", null, worn)));
        when(progression.titles(eq(ME), any()))
                .thenReturn(completedFuture(page(1, List.of(title("me", "t1", MasteryTier.ARGENT)))));

        TitlesScreen screen = titles.screen(ME, new TitlesScreenRequest(null, null, null, null)).join();

        assertThat(screen.equipped()).isNotNull();
        assertThat(screen.equipped().topic()).isNotNull();
        assertThat(screen.titles().content()).hasSize(1);
        assertThat(screen.titles().content().getFirst().topic()).isNotNull();
        verify(topics).cardsByIds(List.of("t1", "t2"));
    }
}
