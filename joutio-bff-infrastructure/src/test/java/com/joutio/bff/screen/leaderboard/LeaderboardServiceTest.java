package com.joutio.bff.screen.leaderboard;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.LeaderboardRows;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.upstream.LeaderboardReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.rank;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Tous les classements : période et portée relayées à leaderboard, lignes et ligne du joueur. */
class LeaderboardServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final LeaderboardReads leaderboards = mock(LeaderboardReads.class);
    private final LeaderboardRows rows = mock(LeaderboardRows.class);
    private final LeaderboardService service = new LeaderboardService(topics, players, leaderboards, rows,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void a_monthly_leaderboard_defaults_to_the_current_month_and_shows_my_row() {
        LeaderboardPeriod december = LeaderboardPeriod.of(YearMonth.of(2026, 12));
        LeaderboardRank ada = rank("t1", "ada", 900, 1);
        LeaderboardRank mine = rank("t1", "me", 100, 42);
        LeaderboardRowItem adaRow = new LeaderboardRowItem(1, new PlayerCard("ada", "Ada", null, false, false), 900);
        LeaderboardRowItem myRow = new LeaderboardRowItem(42, new PlayerCard("me", "Moi", null, false, false), 100);
        when(topics.card("t1")).thenReturn(completedFuture(card("t1", TopicCategory.HISTORY, "Rome", null)));
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(players.profile(ME)).thenReturn(completedFuture(profile("me", "Moi", false).toBuilder()
                .country(new CountryCode("FR")).build()));
        when(leaderboards.page("t1", december, LeaderboardScope.COUNTRY, ME, 0, 20))
                .thenReturn(completedFuture(page(1, List.of(ada))));
        when(leaderboards.rank("t1", december, LeaderboardScope.COUNTRY, ME))
                .thenReturn(completedFuture(Optional.of(mine)));
        when(rows.of(List.of(ada))).thenReturn(completedFuture(List.of(adaRow)));
        when(rows.of(List.of(mine))).thenReturn(completedFuture(List.of(myRow)));

        LeaderboardScreen screen = service.screen(ME, "t1", new LeaderboardScreenRequest(LeaderboardHorizon.MONTHLY,
                null, LeaderboardScope.COUNTRY, null, null)).join();

        assertThat(screen.month()).isEqualTo(YearMonth.of(2026, 12));
        assertThat(screen.country()).isEqualTo("FR");
        assertThat(screen.rows().content()).containsExactly(adaRow);
        assertThat(screen.me()).isEqualTo(myRow);
        assertThat(screen.topic().name()).isEqualTo("Rome");
    }
}
