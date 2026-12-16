package com.joutio.bff.player.infrastructure.out.player;

import com.joutio.bff.player.application.port.out.PlayerBlockPort;
import com.joutio.bff.player.domain.model.BlockRelations;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.concurrent.CompletableFuture;

/** Les blocages par le bus de requêtes de player. */
@Component
@SecondaryAdapter
public class PlayerBlockAdapter implements PlayerBlockPort {

    private final QueryGateway queryGateway;

    public PlayerBlockAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<BlockRelations> blockRelations(PlayerIdentifier playerId) {
        return queryGateway.query(
                        new RelationQuery.GetBlockRelationsQuery(playerId),
                        QueryResponseTypes.multipleInstancesOf(PlayerIdentifier.class))
                .thenApply(players -> new BlockRelations(new HashSet<>(players)));
    }
}
