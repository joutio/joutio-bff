package com.joutio.bff.action.room;

/** La salle qu'un joueur crée lui-même ; les autres origines naissent d'un défi accepté ou d'un appariement. */
public enum NewRoomType {
    /** Un salon partagé par lien : le premier venu devient le second joueur. */
    SHARED,
    /** Un entraînement contre le bot. */
    BOT
}
