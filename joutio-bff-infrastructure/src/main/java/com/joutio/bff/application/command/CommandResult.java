package com.joutio.bff.application.command;

import org.jspecify.annotations.Nullable;

/**
 * Réponse de {@code POST /api/commands/<nom>}.
 *
 * @param id      identifiant de l'agrégat créé par une commande de création ({@code create-room}, {@code create-topic}…),
 *                {@code null} sinon
 * @param version séquence du dernier événement d'agrégat appliqué par la commande ; {@code null} tant que le bus de
 *                commandes ne la renvoie pas ({@code sdk-grpc-commandes}) : le client retire alors son patch optimiste
 *                au premier événement reçu
 */
public record CommandResult(@Nullable String id, @Nullable Long version) {
}
