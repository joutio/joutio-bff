package com.joutio.bff.catalog.infrastructure.in.declaration.progression.request;

import com.joutio.bff.catalog.domain.model.ActivityWindow;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.query.ActivityQuery;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Paramètres de {@code player-activity} : fenêtre d'activité, les 365 derniers jours par défaut. */
public record GetActivityRequest(@NotBlank String userId,
                                 @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

    public ActivityQuery.GetActivityQuery toQuery(LocalDate today) {
        ActivityWindow window = ActivityWindow.of(from, to, today);
        return new ActivityQuery.GetActivityQuery(
                new PlayerIdentifier(userId),
                window.from(),
                window.to());
    }
}
