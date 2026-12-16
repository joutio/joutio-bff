package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * La fenêtre d'activité lue ({@code player-activity}) : les 365 derniers jours par défaut ; une fenêtre inversée ou de
 * plus de 366 jours est refusée ({@code 400}).
 */
public record ActivityWindow(LocalDate from, LocalDate to) implements ValueObject {

    /** Écart maximal entre les deux bornes, en jours. */
    public static final int MAX_DAYS = 366;

    public ActivityWindow {
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw BffError.INVALID_ACTIVITY_RANGE.problem();
        }
    }

    /** La fenêtre demandée ; sans fin, aujourd'hui ; sans début, 364 jours avant la fin. */
    public static ActivityWindow of(@Nullable LocalDate from, @Nullable LocalDate to) {
        LocalDate end = Objects.requireNonNullElseGet(to, LocalDate::now);
        LocalDate start = Objects.requireNonNullElseGet(from, () -> end.minusDays(364));
        return new ActivityWindow(start, end);
    }
}
