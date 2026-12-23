package com.joutio.bff.session.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/** Les règles des sessions : ce qu'est un canal de présence et la grâce d'une session déconnectée. */
public final class SessionRules {

    /** Le canal de l'écran d'un salon, suivi de l'identifiant de la salle : s'y abonner, c'est entrer dans le salon. */
    public static final String ROOM_CHANNEL_PREFIX = "/user/queue/rooms/";

    /**
     * Le canal de l'écran d'une recherche d'adversaire, suivi de l'identifiant de la recherche : le quitter, c'est
     * l'annuler.
     */
    public static final String MATCHMAKING_CHANNEL_PREFIX = "/user/queue/matchmakings/";

    /**
     * Une session déconnectée reste ouverte pendant cette grâce : une connexion perdue un instant (réseau, mise en
     * veille) ne fait ni sortir le joueur de ses écrans ni passer hors ligne.
     */
    public static final Duration DISCONNECT_GRACE = Duration.ofSeconds(10);

    private SessionRules() {
    }

    /** Ce nom désigne-t-il un canal de présence : l'écran d'un salon ou celui d'une recherche ? */
    public static boolean isPresenceChannel(@Nullable String name) {
        return name != null && (designates(name, ROOM_CHANNEL_PREFIX) || designates(name, MATCHMAKING_CHANNEL_PREFIX));
    }

    /** Le nom est-il ce préfixe suivi d'un seul segment non vide ? */
    private static boolean designates(String name, String prefix) {
        if (!name.startsWith(prefix)) {
            return false;
        }
        String id = name.substring(prefix.length());
        return !id.isEmpty() && id.indexOf('/') < 0;
    }

    /** La grâce d'une session déconnectée à {@code disconnectedAt} est-elle échue à {@code at} ? */
    public static boolean graceElapsed(Instant disconnectedAt, Instant at) {
        return !at.isBefore(disconnectedAt.plus(DISCONNECT_GRACE));
    }
}
