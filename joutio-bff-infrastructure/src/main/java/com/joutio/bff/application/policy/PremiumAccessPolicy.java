package com.joutio.bff.application.policy;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserEntitlements;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Droit Premium d'un joueur, lu sans bloquer chez identity ({@code UserAggregate}), qui le juge effectif (accordé, non
 * échu, compte actif) : un achat ou un retrait compte dès la commande suivante, sans attendre le renouvellement du
 * jeton (premium/specs/entitlements.md § 3). Le Premium du joueur connecté se lit aussi dans {@link Accounts}.
 */
@Component
public class PremiumAccessPolicy {

    private final QueryGateway queryGateway;

    public PremiumAccessPolicy(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /** Utilisable pour un tiers : créateur d'un sujet, invité d'une équipe. */
    public CompletableFuture<Boolean> premium(String userId) {
        return queryGateway.query(new UserQuery.GetUserEntitlementsQuery(new UserIdentifier(userId)),
                        QueryResponseTypes.instanceOf(UserEntitlements.class))
                .thenApply(UserEntitlements::premium);
    }
}
