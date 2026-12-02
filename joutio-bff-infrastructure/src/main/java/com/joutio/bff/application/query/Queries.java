package com.joutio.bff.application.query;

import com.joutio.bff.application.problem.BffError;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Catalogue des requêtes du BFF : les ressources ({@link Query}, déclarées en beans par contexte) et les flux d'agrégat.
 * Résout une destination STOMP et lit la valeur courante d'une ressource.
 *
 * <p>La lecture passe par la même requête et la même règle d'accès que l'abonnement, sans cache du BFF : la
 * projection émet au commit, donc une valeur lue après un événement en a au moins la version.</p>
 */
@Service
public class Queries {

    private final List<QuerySource<?, ?>> sources;
    private final Map<String, Query<?, ?>> resources = new HashMap<>();
    private final QueryGateway queryGateway;

    @Autowired
    public Queries(ObjectProvider<QuerySource<?, ?>> sources, QueryGateway queryGateway) {
        this(sources.orderedStream().toList(), queryGateway);
    }

    public Queries(List<QuerySource<?, ?>> sources, QueryGateway queryGateway) {
        this.sources = List.copyOf(sources);
        this.queryGateway = queryGateway;
        Map<String, QuerySource<?, ?>> prefixes = new HashMap<>();
        for (QuerySource<?, ?> source : this.sources) {
            QuerySource<?, ?> clash = prefixes.putIfAbsent(source.destinationPrefix(), source);
            if (clash != null || !source.destinationPrefix().endsWith("/")) {
                throw new IllegalStateException("Invalid or duplicated query destination prefix "
                        + source.destinationPrefix());
            }
            if (source instanceof Query<?, ?> query) {
                resources.put(query.name(), query);
            }
        }
    }

    /** Une source et sa clé, résolues depuis une destination STOMP. */
    public record Target(QuerySource<?, ?> source, String key) {

        public String destination() {
            return source.destinationPrefix() + key;
        }
    }

    /** La source servie sur cette destination exacte (préfixe + clé sans {@code /}). */
    public Optional<Target> resolve(String destination) {
        for (QuerySource<?, ?> source : sources) {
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

    /** Les ressources du catalogue (OpenAPI). */
    public Collection<Query<?, ?>> resources() {
        return resources.values();
    }

    /** Valeur courante d'une ressource, lue chez le service propriétaire. */
    public CompletableFuture<QueryValue<?>> read(String name, String key, String userId) {
        Query<?, ?> query = resources.get(name);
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

    private <R> CompletableFuture<QueryValue<?>> read(Query<R, ?> query, String key) {
        return queryGateway.query(query.query(key), query.initialResponseType())
                .thenCompose(response -> response == null
                        ? CompletableFuture.failedFuture(BffError.QUERY_VALUE_NOT_FOUND.problem()
                                .with("query", query.name())
                                .with("key", key))
                        : CompletableFuture.completedFuture(query.value(key, response)));
    }
}
