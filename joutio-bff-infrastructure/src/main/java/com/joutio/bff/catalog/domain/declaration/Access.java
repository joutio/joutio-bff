package com.joutio.bff.catalog.domain.declaration;

/**
 * Règle d'accès d'une requête, évaluée au {@code SUBSCRIBE} et à la lecture : <b>locale, sans I/O</b>. Une règle qui
 * demande une donnée passe chez le service propriétaire, et la requête porte le lecteur.
 */
@FunctionalInterface
public interface Access {

    /** Personne : la valeur par défaut d'une requête tant qu'aucune règle n'est déclarée. */
    Access NONE = (userId, key) -> false;

    /** Tout joueur connecté. */
    Access AUTHENTICATED = (userId, key) -> userId != null;

    /** Le seul joueur de la clé. */
    Access SELF = (userId, key) -> userId != null && userId.equals(key);

    /** Le lecteur d'une relation : clé {@code lecteur:cible} dont le lecteur est le joueur connecté. */
    Access VIEWER = (userId, key) -> userId != null && key.startsWith(userId + ":") && key.length() > userId.length() + 1;

    /** L'une des deux parties d'une paire : clé {@code a:b} dont le joueur connecté est {@code a} ou {@code b}. */
    Access PARTY = (userId, key) -> userId != null
            && (VIEWER.allows(userId, key) || key.endsWith(":" + userId) && key.length() > userId.length() + 1);

    boolean allows(String userId, String key);
}
