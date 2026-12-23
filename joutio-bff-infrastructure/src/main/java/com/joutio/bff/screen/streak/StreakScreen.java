package com.joutio.bff.screen.streak;

import com.joutio.bff.screen.shared.MicahRewardItem;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.ActivityDay;

import java.time.LocalDate;
import java.util.List;

/**
 * La Série : la série de jours joués en cours, son record, les jours actifs, le calendrier de la fenêtre, et la carte
 * de la récompense Micah.
 *
 * @param days les jours joués de la fenêtre, avec leur nombre de parties ; un jour absent n'a pas été joué
 */
public record StreakScreen(int currentStreak,
                           int longestStreak,
                           int totalActiveDays,
                           LocalDate from,
                           LocalDate to,
                           List<ActivityDay> days,
                           MicahRewardItem micah) {

    public StreakScreen {
        days = List.copyOf(days);
    }

    public static StreakScreen of(ActivityWindow window, Activity activity, MicahRewardItem micah) {
        return new StreakScreen(
                activity.currentStreak(),
                activity.longestStreak(),
                activity.totalActiveDays(),
                window.from(),
                window.to(),
                activity.days(),
                micah);
    }
}
