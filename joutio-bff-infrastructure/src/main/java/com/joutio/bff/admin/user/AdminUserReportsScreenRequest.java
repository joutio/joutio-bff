package com.joutio.bff.admin.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de {@code GET /api/admin/user-reports} : la file des joueurs signalés, groupée par joueur ; signalements
 * ouverts et dernier signalement d'abord par défaut, 20 par page.
 */
public record AdminUserReportsScreenRequest(@Nullable UserReportQueue queue,
                                      @Nullable Boolean suspendedOnly,
                                      @Nullable UserReportSort sort,
                                      @Nullable @Min(0) Integer page,
                                      @Nullable @Min(1) @Max(100) Integer size) {
}
