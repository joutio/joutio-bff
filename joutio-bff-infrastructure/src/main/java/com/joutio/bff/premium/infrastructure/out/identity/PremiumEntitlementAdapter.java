package com.joutio.bff.premium.infrastructure.out.identity;

import com.joutio.bff.premium.domain.port.out.PremiumEntitlementPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserEntitlements;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Le droit Premium par le bus de requêtes d'identity. */
@Component
@SecondaryAdapter
public class PremiumEntitlementAdapter implements PremiumEntitlementPort {

    private final QueryGateway queryGateway;

    public PremiumEntitlementAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Boolean> premium(UserIdentifier userId) {
        return queryGateway.query(
                        new UserQuery.GetUserEntitlementsQuery(userId),
                        QueryResponseTypes.instanceOf(UserEntitlements.class))
                .thenApply(UserEntitlements::premium);
    }
}
