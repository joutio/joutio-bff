package com.joutio.bff.screen.leaderboard;

import com.joutio.leaderboard.domain.model.LeaderboardScope;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de Tous les classements : période ({@code ALL_TIME} par défaut), mois d'un classement mensuel
 * ({@code AAAA-MM}, le mois courant en UTC s'il est absent), portée ({@code WORLD} par défaut), page et taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record LeaderboardScreenRequest(@Nullable LeaderboardHorizon period,
                                       @Nullable @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") String month,
                                       @Nullable LeaderboardScope scope,
                                       @Nullable @Min(0) Integer page,
                                       @Nullable @Min(1) @Max(50) Integer size) {
}
