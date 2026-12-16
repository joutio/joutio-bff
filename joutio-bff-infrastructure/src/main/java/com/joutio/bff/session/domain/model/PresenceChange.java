package com.joutio.bff.session.domain.model;

/** Ce que la première ou la dernière session d'une portée change à la présence du joueur. */
public enum PresenceChange {
    /** Première session : le joueur passe en ligne. */
    ONLINE,
    /** Dernière session : le joueur passe hors ligne. */
    OFFLINE,
    /** Première session dans une salle : le joueur y entre. */
    ROOM_ENTERED,
    /** Dernière session dans une salle : le joueur en sort. */
    ROOM_LEFT
}
