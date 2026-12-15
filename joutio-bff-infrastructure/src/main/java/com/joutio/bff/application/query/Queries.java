package com.joutio.bff.application.query;

import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.application.problem.BffError;
import org.axonframework.queryhandling.GenericQueryMessage;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryResponseMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Catalogue des requêtes du BFF : les ressources ({@link Query}, déclarées en beans par contexte). Résout une destination STOMP et lit la valeur courante d'une ressource.
 *
 * <p>La lecture passe par la même requête et la même règle d'accès que l'abonnement, sans cache du BFF : la
 * projection émet au commit, donc une valeur lue après un envoi en a au moins la version. Elle passe par le
 * {@link QueryBus}, qui rend le message de réponse : le BFF en relaie le JSON reçu ({@link BusSerializer}) sans
 * désérialiser le record.</p>
 */
@Service
public class Queries {

    private final Map<String, Query<?>> resources = new HashMap<>();
    private final QueryBus queryBus;
    private final BusSerializer busSerializer;

    @Autowired
    public Queries(ObjectProvider<Query<?>> queries, QueryBus queryBus, BusSerializer busSerializer) {
        this(queries.orderedStream().toList(), queryBus, busSerializer);
    }

    public Queries(List<Query<?>> queries, QueryBus queryBus, BusSerializer busSerializer) {
        this.queryBus = queryBus;
        this.busSerializer = busSerializer;
        for (Query<?> query : queries) {
            if (resources.putIfAbsent(query.name(), query) != null) {
                throw new IllegalStateException("Duplicated query " + query.name());
            }
        }
    }

    /** Une ressource et sa clé, résolues depuis une destination STOMP. */
    public record Target(Query<?> source, String key) {

        public String destination() {
            return source.destinationPrefix() + key;
        }
    }

    /** La ressource servie sur cette destination exacte (préfixe + clé sans {@code /}). */
    public Optional<Target> resolve(String destination) {
        for (Query<?> source : resources.values()) {
            String prefix = source.destinationPrefix();
            if (destination.startsWith(prefix)) {
                String key = destination.substring(prefix.length());
                if (!key.isEmpty() && key.indexOf('/') < 0) {
                    return Optional.of(new Target(source, key));
                }
            }
        }
        return Optional.empty();
    }

    /** Valeur courante d'une ressource, lue chez le service propriétaire. */
    public CompletableFuture<QueryValue<?>> read(String name, String key, String userId) {
        Query<?> query = resources.get(name);
        if (query == null) {
            return CompletableFuture.failedFuture(BffError.UNKNOWN_QUERY.problem().with("query", name));
        }
        if (!query.canSubscribe(userId, key)) {
            return CompletableFuture.failedFuture(BffError.QUERY_FORBIDDEN.problem()
                    .with("query", name)
                    .with("key", key));
        }
        return read(query, key);
    }

    private <R> CompletableFuture<QueryValue<?>> read(Query<R> query, String key) {
        return queryBus.query(new GenericQueryMessage<>(query.query(key), query.valueType()))
                .thenCompose(response -> value(query, key, response));
    }

    private CompletableFuture<QueryValue<?>> value(Query<?> query, String key, QueryResponseMessage<?> response) {
        if (response.isExceptional()) {
            return CompletableFuture.failedFuture(response.exceptionResult());
        }
        String json = busSerializer.payloadJson(response);
        if (json == null) {
            return CompletableFuture.failedFuture(BffError.QUERY_VALUE_NOT_FOUND.problem()
                    .with("query", query.name())
                    .with("key", key));
        }
        return CompletableFuture.completedFuture(query.value(key, json));
    }}
