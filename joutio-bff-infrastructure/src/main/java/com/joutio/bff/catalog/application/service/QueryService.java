package com.joutio.bff.catalog.application.service;

import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryTarget;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.catalog.application.port.in.ReadQueryUseCase;
import com.joutio.bff.catalog.application.port.in.ResolveQueryUseCase;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.annotation.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Catalogue des requêtes du BFF : les ressources ({@link SubscribableQueryDeclaration}, déclarées en beans par contexte). Résout une
 * destination STOMP et lit la valeur courante d'une ressource.
 *
 * <p>La lecture passe par la même requête et la même règle d'accès que l'abonnement, sans cache du BFF : la
 * projection émet au commit, donc une valeur lue après un envoi en a au moins la version. Le JSON du record est relayé
 * tel que le service propriétaire l'a sérialisé ({@link CatalogBusPort#valueJson}).</p>
 */
@Service
public class QueryService implements ResolveQueryUseCase, ReadQueryUseCase {

    private final Map<String, SubscribableQueryDeclaration<?>> resources = new HashMap<>();
    private final CatalogBusPort bus;

    public QueryService(List<SubscribableQueryDeclaration<?>> queries, CatalogBusPort bus) {
        this.bus = bus;
        for (SubscribableQueryDeclaration<?> query : queries) {
            if (resources.putIfAbsent(query.name(), query) != null) {
                throw new IllegalStateException("Duplicated query " + query.name());
            }
        }
    }

    @Override
    public Optional<QueryTarget> resolve(String destination) {
        for (SubscribableQueryDeclaration<?> source : resources.values()) {
            String prefix = source.destinationPrefix();
            if (destination.startsWith(prefix)) {
                String key = destination.substring(prefix.length());
                if (!key.isEmpty() && key.indexOf('/') < 0) {
                    return Optional.of(new QueryTarget(source, key));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public CompletableFuture<QueryValue<?>> read(String name, String key, SessionPlayer player) {
        SubscribableQueryDeclaration<?> query = resources.get(name);
        if (query == null) {
            return CompletableFuture.failedFuture(BffError.UNKNOWN_QUERY.problem().with("query", name));
        }
        if (!query.canSubscribe(player, key)) {
            return CompletableFuture.failedFuture(BffError.QUERY_FORBIDDEN.problem()
                    .with("query", name)
                    .with("key", key));
        }
        return bus.valueJson(query, key).thenCompose(json -> value(query, key, json));
    }

    private static CompletableFuture<QueryValue<?>> value(SubscribableQueryDeclaration<?> query, String key, String json) {
        if (json == null) {
            return CompletableFuture.failedFuture(BffError.QUERY_VALUE_NOT_FOUND.problem()
                    .with("query", query.name())
                    .with("key", key));
        }
        return CompletableFuture.completedFuture(query.value(key, json));
    }
}
