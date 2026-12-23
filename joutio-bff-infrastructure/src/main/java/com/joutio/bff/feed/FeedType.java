package com.joutio.bff.feed;

/** Ce qui a changé pour le joueur, donc les écrans à relire. */
public enum FeedType {
    /** Son compte : Premium, suspension, date de naissance, CGU. */
    ACCOUNT,
    /** Un défi reçu ou envoyé. */
    CHALLENGES,
    /** Une salle dont il est participant. */
    ROOMS,
    /** Sa boîte de notifications. */
    NOTIFICATIONS,
    /** Son profil public. */
    PROFILE,
    /** Ses réglages, ou ses préférences de notification. */
    SETTINGS,
    /** Son bilan des duels, son activité (série de jours joués), ses badges ou ses titres. */
    PROGRESSION,
    /** Son casier : ce qu'il porte, ou ce qu'il possède (style débloqué, Premium, palier atteint). */
    LOCKER,
    /** Un suivi dont il est l'une des deux parties ; l'id est l'autre joueur. */
    FOLLOWS,
    /** Un blocage dont il est l'une des deux parties ; l'id est l'autre joueur. */
    BLOCKS,
    /** Ses sujets suivis. */
    FOLLOWED_TOPICS,
    /** Une de ses parties, créée ou terminée (bannière « Rejoindre »). */
    GAMES,
    /** La récompense d'un de ses duels : sa part comptée (XP, Elo, badge) ou l'Elo compté de son adversaire. */
    GAME_REWARD,
    /** Un sujet de son atelier : le sujet, son équipe, ses questions ou ses signalements ; l'id est le sujet. */
    WORKSHOP
}
