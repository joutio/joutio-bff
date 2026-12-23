package com.joutio.bff.screen.streak;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Paramètres de la Série : la fenêtre du calendrier ({@link ActivityWindow}, les 365 derniers jours par défaut). */
public record StreakScreenRequest(@Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
}
