package com.joutio.bff.session.domain.model;

/** Le compte du joueur connecté, tel qu'identity le sert au BFF. */
public enum SessionStanding {
    /** Compte actif. */
    ACTIVE,
    /** Compte suspendu (échéance future, ou définitive). */
    SUSPENDED,
    /** Compte inconnu d'identity, ou supprimé : le jeton ne vaut plus rien. */
    UNKNOWN,
    /** Compte pas encore reçu, ou illisible : le joueur passe (la disponibilité prime). */
    UNVERIFIED
}
