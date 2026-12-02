package com.joutio.bff.application.query;

/**
 * Valeur complète d'une ressource : réponse de {@code GET /api/queries/<requête>/{clé}}, et message de
 * {@code /topic/queries/<requête>/{clé}} à l'ouverture de la requête sur un pod ou après une réouverture. Le client la garde si
 * sa {@code version} dépasse celle qu'il détient.
 *
 * @param query    nom de la requête
 * @param key     clé de la ressource
 * @param version séquence du dernier événement appliqué (compteur pour une liste)
 * @param payload le {@code *Response} du service propriétaire, relayé tel quel
 */
public record QueryValue<R>(String query, String key, long version, R payload) {
}
