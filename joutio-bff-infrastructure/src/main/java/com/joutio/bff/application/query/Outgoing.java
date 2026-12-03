package com.joutio.bff.application.query;

import java.util.concurrent.CompletableFuture;

/**
 * Un message prêt à relayer.
 *
 * @param version  version monotone (séquence de l'agrégat)
 * @param replaces {@code true} si le message suffit à lui seul à un nouvel abonné (valeur entière) ; {@code false}
 *                 s'il s'applique sur les messages précédents (événement d'une ressource), que le pont rejoue alors
 *                 avant lui
 * @param message  message STOMP, asynchrone ; {@code null} pour ne rien pousser
 */
public record Outgoing(long version, boolean replaces, CompletableFuture<?> message) {
}
