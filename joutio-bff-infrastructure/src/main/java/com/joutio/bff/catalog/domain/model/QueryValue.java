package com.joutio.bff.catalog.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Valeur d'une ressource : réponse de {@code GET /api/queries/<requête>/{clé}} et message de
 * {@code /topic/queries/<requête>/{clé}}. Le client la garde si sa {@code version} n'est pas plus ancienne que celle
 * qu'il détient.
 *
 * @param query   nom de la requête
 * @param key     clé de la ressource
 * @param version séquence du dernier événement appliqué (compteur pour une liste)
 * @param payload le record du service propriétaire, relayé tel quel ; {@code null} pour une ressource supprimée
 */
public record QueryValue<R>(String query, String key, long version, R payload) implements ValueObject {
}
