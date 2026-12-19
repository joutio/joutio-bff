package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Lecture d'une salle et de la progression d'un joueur pour préparer une commande de matchmaking. */
public final class RoomRules {

    /** L'Elo d'un joueur sans progression, pour l'appariement. */
    public static final Rating DEFAULT_RATING = new Rating(200);

    private RoomRules() {
    }

    /** Premier délai de réessai d'une salle encore inconnue, doublé à chaque tentative jusqu'au plafond. */
    public static final Duration FIRST_ENTRY_RETRY_DELAY = Duration.ofMillis(150);
    public static final Duration MAX_ENTRY_RETRY_DELAY = Duration.ofSeconds(1);

    /**
     * Les délais entre les tentatives d'entrée dans une salle encore inconnue : doublés de
     * {@link #FIRST_ENTRY_RETRY_DELAY} à {@link #MAX_ENTRY_RETRY_DELAY}, tant que leur somme tient dans la grâce.
     */
    public static List<Duration> entryRetryDelays(Duration grace) {
        List<Duration> delays = new ArrayList<>();
        Duration elapsed = Duration.ZERO;
        Duration delay = FIRST_ENTRY_RETRY_DELAY;
        while (elapsed.plus(delay).compareTo(grace) <= 0) {
            delays.add(delay);
            elapsed = elapsed.plus(delay);
            delay = delay.multipliedBy(2);
            if (delay.compareTo(MAX_ENTRY_RETRY_DELAY) > 0) {
                delay = MAX_ENTRY_RETRY_DELAY;
            }
        }
        return List.copyOf(delays);
    }

    /** L'Elo du joueur pour matchmaking (jamais négatif), ou {@code null} sans progression. */
    public static @Nullable Rating rating(@Nullable DuelProgress progress) {
        if (progress == null) {
            return null;
        }
        return new Rating(Math.max(0, progress.rating().value()));
    }
}
