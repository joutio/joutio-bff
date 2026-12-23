package com.joutio.bff.screen.streak;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.progression.domain.query.ActivityDay;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.activity;
import static com.joutio.bff.screen.ScreenFixtures.badges;
import static com.joutio.bff.screen.ScreenFixtures.locker;
import static com.joutio.bff.screen.ScreenFixtures.rewards;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** La Série : l'activité de la fenêtre et la carte Micah. */
class StreakServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    private final PlayerReads players = mock(PlayerReads.class);
    private final ProgressionReads progression = mock(ProgressionReads.class);
    private final StreakService streak = new StreakService(players, progression, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void without_window_the_last_365_days_are_read() {
        LocalDate from = TODAY.minusDays(364);
        when(progression.activity(ME, from, TODAY)).thenReturn(completedFuture(
                activity("me", 3, 9, new ActivityDay(TODAY, 2))));
        when(progression.badges("me")).thenReturn(completedFuture(badges(3, false)));
        when(progression.rewards(ME)).thenReturn(completedFuture(rewards("me", false)));
        when(players.locker(ME)).thenReturn(completedFuture(locker("me", null, null)));

        StreakScreen screen = streak.screen(ME, new StreakScreenRequest(null, null)).join();

        assertThat(screen.from()).isEqualTo(from);
        assertThat(screen.to()).isEqualTo(TODAY);
        assertThat(screen.currentStreak()).isEqualTo(3);
        assertThat(screen.longestStreak()).isEqualTo(9);
        assertThat(screen.days()).hasSize(1);
        assertThat(screen.micah().unlocked()).isFalse();
    }
}
