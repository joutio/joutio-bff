package com.joutio.bff.screen.home;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HomeServiceTest {

    private static final com.joutio.player.domain.identifier.PlayerIdentifier PLAYER =
            new com.joutio.player.domain.identifier.PlayerIdentifier("me");
    private static final com.joutio.progression.domain.identifier.PlayerIdentifier PROGRESSION_PLAYER =
            new com.joutio.progression.domain.identifier.PlayerIdentifier("me");

    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final HomeService home = new HomeService(players, progression, topics, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        when(players.profile(ME)).thenReturn(completedFuture(profile("me", "Ada", false)));
        when(progression.duel(ME)).thenReturn(completedFuture(DuelProgress.initial(PROGRESSION_PLAYER)));
        when(progression.activity(ME, today, today))
                .thenReturn(completedFuture(new Activity(PROGRESSION_PLAYER, 2, 2, today, 1, List.of())));
        when(topics.trending(HomeScreen.RAIL_SIZE))
                .thenReturn(completedFuture(List.of(card("t1", TopicCategory.HISTORY, "Histoire", null))));
        when(topics.cards(any())).thenReturn(completedFuture(
                new SearchResponse<>(List.of(), 0, HomeScreen.RAIL_SIZE, 0, 0, List.of(), true, true, true)));
    }

    @Test
    void the_home_reads_the_header_and_the_rails() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(PLAYER)));

        HomeScreen screen = home.screen(ME, true).join();

        assertThat(screen.streak()).isEqualTo(2);
        assertThat(screen.premium()).isTrue();
        assertThat(screen.trending()).hasSize(1);
    }
}
