package com.joutio.bff.upstream;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Les requêtes d'abonnement d'un service (subscription queries d'Axon) : leurs mises à jour, ou la première valeur
 * projetée d'une ressource tout juste créée. L'abonnement se ferme dès que l'appelant n'en a plus besoin.
 */
final class SubscriptionQueries {

    private SubscriptionQueries() {
    }

    /**
     * Les mises à jour, sans la valeur initiale : l'appelant vient de lire l'écran. L'abonnement s'ouvre à la
     * souscription du flux et se ferme à sa fin ; la perte des fournisseurs arrive en erreur du flux.
     */
    static <I, U> Flux<U> updates(QueryGateway queries, Object query, ResponseType<I> initial, ResponseType<U> update) {
        return Flux.defer(() -> {
            SubscriptionQueryResult<I, U> result = queries.subscriptionQuery(query, initial, update);
            return result.initialResult().then().thenMany(result.updates()).doFinally(_ -> result.cancel());
        });
    }

    /**
     * La ressource telle que sa projection l'écrit : tout de suite si elle l'est déjà, sinon dès qu'elle l'est (la
     * commande qui l'a créée a répondu avant sa projection) ; {@code null} si rien n'arrive dans {@code grace}.
     */
    static <T> CompletableFuture<@Nullable T> projected(QueryGateway queries, Object query, Class<T> type,
                                                        Duration grace) {
        SubscriptionQueryResult<T, T> result = queries.subscriptionQuery(query,
                QueryResponseTypes.instanceOf(type), QueryResponseTypes.instanceOf(type));
        return result.initialResult()
                .concatWith(result.updates())
                .next()
                .timeout(grace, Mono.empty())
                .doFinally(_ -> result.cancel())
                .toFuture();
    }
}
