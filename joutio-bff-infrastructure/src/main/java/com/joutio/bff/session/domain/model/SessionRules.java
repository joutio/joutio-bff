package com.joutio.bff.session.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/** Les règles des sessions : ce qu'est un canal de présence et la grâce d'une session déconnectée. */
public final class SessionRules {

    /** Le nom d'un canal de présence se termine ainsi ({@code /topic/rooms/{id}/presence}). */
    public static final String PRESENCE_SUFFIX = "/presence";

    /**
     * Une session déconnectée reste ouverte pendant cette grâce : une connexion perdue un instant (réseau, mise en
     * veille) ne fait ni sortir le joueur de ses écrans ni passer hors ligne.
     */
    public static final Duration DISCONNECT_GRACE = Duration.ofSeconds(10);

    private SessionRules() {
    }

    /** Ce nom désigne-t-il un canal de présence ? */
    public static boolean isPresenceChannel(@Nullable String name) {
        return name != null && name.length() > PRESENCE_SUFFIX.length() && name.endsWith(PRESENCE_SUFFIX);
    }

    /** La grâce d'une session déconnectée à {@code disconnectedAt} est-elle échue à {@code at} ? */
    public static boolean graceElapsed(Instant disconnectedAt, Instant at) {
        return !at.isBefore(disconnectedAt.plus(DISCONNECT_GRACE));
    }
}
