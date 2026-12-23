package com.joutio.bff.upstream;

import org.axonframework.queryhandling.SubscriptionQueryResult;
import reactor.core.publisher.Mono;

import java.util.concurrent.CompletableFuture;

/**
 * L'attente de la projection d'une ressource que l'appelant va créer : l'abonnement est ouvert avant sa commande, pour
 * qu'aucune mise à jour ne lui échappe, et fermé une fois la ressource projetée, la commande refusée ou le délai passé.
 */
public final class ProjectionWatch {

    private final SubscriptionQueryResult<?, ?> subscription;
    private final Mono<Void> projected;

    ProjectionWatch(SubscriptionQueryResult<?, ?> subscription, Mono<Void> projected) {
        this.subscription = subscription;
        this.projected = projected;
    }

    /** La commande, puis la projection de ce qu'elle crée (au plus le délai de projection, sans erreur au-delà). */
    public CompletableFuture<Void> after(CompletableFuture<?> command) {
        return command.thenCompose(_ -> projected.toFuture()).whenComplete((_, _) -> subscription.cancel());
    }
}
