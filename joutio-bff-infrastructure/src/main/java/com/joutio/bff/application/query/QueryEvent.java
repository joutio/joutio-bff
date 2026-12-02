package com.joutio.bff.application.query;

/**
 * Événement d'une ressource, poussé sur {@code /topic/queries/<requête>/{clé}}. Le client l'applique à sa valeur par le
 * réducteur de la feature si sa {@code version} dépasse celle qu'il détient ; les versions peuvent avoir des trous
 * (événements internes non publiés).
 *
 * @param query    nom de la requête
 * @param key     clé de la ressource
 * @param version {@code sequenceNumber} de l'enveloppe émise par la projection
 * @param type    nom simple de la classe du {@code *EventResponse} (discriminant du contrat)
 * @param payload le {@code *EventResponse} du service propriétaire, relayé tel quel
 */
public record QueryEvent(String query, String key, long version, String type, Object payload) {
}
