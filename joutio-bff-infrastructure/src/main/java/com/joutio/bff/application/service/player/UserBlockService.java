package com.joutio.bff.application.service.player;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.domain.exception.BffError;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;


/**
 * Garde de blocage entre joueurs (player). L'effet est symétrique : ni l'un ni l'autre ne peut défier, suivre,
 * rejoindre le salon de l'autre ni lui être apparié. La garde lit les relations dans les deux sens et refuse par un
 * problème générique ({@code player:unavailable}).
 */
@Component
@Service
public class UserBlockService {

    private final QueryGateway queryGateway;

    public UserBlockService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /** Joueurs en relation de blocage avec {@code userId}, dans un sens ou dans l'autre. */
    public CompletableFuture<Set<String>> relations(String userId) {
        return queryGateway.query(
                        new RelationQuery.GetBlockRelationsQuery(new PlayerIdentifier(userId)),
                        QueryResponseTypes.multipleInstancesOf(PlayerIdentifier.class))
                .thenApply(players -> players.stream()
                        .map(PlayerIdentifier::value)
                        .collect(Collectors.toUnmodifiableSet()));
    }

    /** Refuse l'action si l'un des deux joueurs a bloqué l'autre. */
    public CompletableFuture<Void> requireNotBlocked(String userId, String otherId) {
        return relations(userId).thenAccept(relations -> {
            if (relations.contains(otherId)) {
                throw BffError.PLAYER_UNAVAILABLE.problem().with("userId", otherId);
            }
        });
    }
}
