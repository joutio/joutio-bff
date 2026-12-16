package com.joutio.bff.catalog.infrastructure.out.bus;

import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.catalog.infrastructure.support.RawJsonVersion;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import io.micrometer.core.instrument.MeterRegistry;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.GenericQueryMessage;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Le catalogue sur le bus Axon : la lecture passe par le {@link QueryBus}, qui rend le message de réponse dont le BFF
 * relaie le JSON reçu ({@link BusSerializer}) sans désérialiser le record ; les lectures ponctuelles passent par
 * {@link QueryGateway} (relais) ou par la fabrique préparée de la déclaration. Les refus des services propriétaires
 * sont comptés par commande et par type ({@code joutio.commands.refused}).
 */
@Component
@SecondaryAdapter
public class CatalogBusAdapter implements CatalogBusPort {

    private final QueryBus queryBus;
    private final BusSerializer busSerializer;
    private final QueryGateway queryGateway;
    private final CommandGateway commandGateway;
    private final MeterRegistry meters;

    public CatalogBusAdapter(QueryBus queryBus,
                             BusSerializer busSerializer,
                             QueryGateway queryGateway,
                             CommandGateway commandGateway,
                             MeterRegistry meters) {
        this.queryBus = queryBus;
        this.busSerializer = busSerializer;
        this.queryGateway = queryGateway;
        this.commandGateway = commandGateway;
        this.meters = meters;
    }

    @Override
    public <R> CompletableFuture<@Nullable QueryValue<String>> value(SubscribableQueryDeclaration<R> query, String key) {
        ResponseType<R> valueType = QueryResponseTypes.instanceOf(query.responseType());
        GenericQueryMessage<Object, R> message = new GenericQueryMessage<>(query.query(key), valueType);
        return queryBus.query(message).thenCompose(response -> {
            if (response.isExceptional()) {
                return CompletableFuture.failedFuture(response.exceptionResult());
            }
            String json = busSerializer.payloadJson(response);
            if (json == null) {
                return CompletableFuture.completedFuture(null);
            }
            return CompletableFuture.completedFuture(new QueryValue<>(query.name(), key, RawJsonVersion.of(json), json));
        });
    }

    @Override
    public <P> CompletableFuture<Object> run(QueryDeclaration<P> read, SessionPlayer player, P params) {
        if (read.relays()) {
            ResponseType<?> responseType = switch (read.shape()) {
                case ONE -> QueryResponseTypes.instanceOf(read.responseType());
                case LIST -> QueryResponseTypes.multipleInstancesOf(read.responseType());
                case PAGE -> QueryResponseTypes.searchResponseOf(read.responseType());
            };
            return queryGateway.query(read.relayedQuery(player, params), responseType)
                    .thenApply(result -> (Object) result);
        }
        return read.prepared(player, params).toCompletableFuture().thenApply(result -> (Object) result);
    }

    @Override
    public CompletableFuture<Object> send(String name, Object command) {
        CompletableFuture<Object> sent = commandGateway.send(command);
        return sent.whenComplete((_, error) -> {
            String type = refusal(error);
            if (type != null) {
                meters.counter("joutio.commands.refused", "command", name, "type", type).increment();
            }
        });
    }

    /**
     * Type RFC 7807 d'un refus du service propriétaire ({@code CommandExecutionException.details.type}), compté par
     * {@code joutio.commands.refused} (réponses tardives d'un duel, par exemple) ; {@code null} sinon.
     */
    private static String refusal(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof CommandExecutionException execution) {
                return execution.getDetails()
                        .filter(Map.class::isInstance)
                        .map(details -> ((Map<?, ?>) details).get("type"))
                        .map(String::valueOf)
                        .orElse(null);
            }
        }
        return null;
    }
}
