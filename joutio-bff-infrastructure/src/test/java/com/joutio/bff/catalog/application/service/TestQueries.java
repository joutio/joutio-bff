package com.joutio.bff.catalog.application.service;

import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.catalog.infrastructure.out.bus.CatalogBusAdapter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryGateway;

import static org.mockito.Mockito.mock;

/** Sources de test : une ressource personnelle du catalogue. */
public final class TestQueries {

    private TestQueries() {
    }

    public record GetScoreQuery(String userId) {
    }

    /** Record du service propriétaire, versionné par la séquence de son agrégat. */
    public record ScoreResponse(String userId, int points, long version) {
    }

    /** Le bus du catalogue sur ce {@link QueryBus}, sans lecture ponctuelle ni commande. */
    public static CatalogBusPort bus(QueryBus queryBus, BusSerializer busSerializer) {
        return new CatalogBusAdapter(queryBus,
                busSerializer,
                mock(QueryGateway.class),
                mock(CommandGateway.class),
                new SimpleMeterRegistry());
    }

    /** {@code /topic/queries/score/{userId}}, réservée au joueur lui-même. */
    public static SubscribableQueryDeclaration<ScoreResponse> score() {
        return SubscribableQueryDeclaration.of("score", GetScoreQuery::new, ScoreResponse.class)
                .access(Access.SELF);
    }
}
