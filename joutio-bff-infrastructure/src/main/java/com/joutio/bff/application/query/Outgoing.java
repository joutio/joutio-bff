package com.joutio.bff.application.query;

import java.util.concurrent.CompletableFuture;

/**
 * Un message prêt à relayer.
 *
 * @param version  version monotone (séquence de l'agrégat, ou compteur d'une liste)
 * @param replaces {@code true} si le message suffit à lui seul à un nouvel abonné (valeur complète, ou événement d'un
 *                 flux d'agrégat dont le client relit l'historique) ; {@code false} s'il s'applique sur les messages
 *                 précédents (événement d'une ressource), que le pont rejoue alors avant lui
 * @param message  message STOMP, asynchrone (un flux d'agrégat peut l'enrichir) ; {@code null} pour ne rien pousser
 */
public record Outgoing(long version, boolean replaces, CompletableFuture<?> message) {
}
