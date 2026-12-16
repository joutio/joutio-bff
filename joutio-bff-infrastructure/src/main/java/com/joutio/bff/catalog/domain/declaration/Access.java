package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.account.domain.model.SessionPlayer;

/**
 * Règle d'accès d'une requête, évaluée au {@code SUBSCRIBE} et à la lecture sur le joueur connecté : <b>locale, sans
 * I/O</b>. Une règle qui demande une donnée passe chez le service propriétaire, et la requête porte le lecteur.
 */
@FunctionalInterface
public interface Access {

    /** Personne : la valeur par défaut d'une requête tant qu'aucune règle n'est déclarée. */
    Access NONE = (player, key) -> false;

    /** Tout joueur connecté. */
    Access AUTHENTICATED = (player, key) -> true;

    /** Le seul joueur de la clé. */
    Access SELF = (player, key) -> player.userId().value().equals(key);

    /** Le lecteur d'une relation : clé {@code lecteur:cible} dont le lecteur est le joueur connecté. */
    Access VIEWER = (player, key) -> {
        String userId = player.userId().value();
        return key.startsWith(userId + ":") && key.length() > userId.length() + 1;
    };

    /** L'une des deux parties d'une paire : clé {@code a:b} dont le joueur connecté est {@code a} ou {@code b}. */
    Access PARTY = (player, key) -> {
        String userId = player.userId().value();
        boolean second = key.endsWith(":" + userId) && key.length() > userId.length() + 1;
        return VIEWER.allows(player, key) || second;
    };

    boolean allows(SessionPlayer player, String key);
}
