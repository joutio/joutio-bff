package com.joutio.bff.topic.infrastructure.out.identity;

import com.joutio.bff.topic.application.port.out.MemberPremiumPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserEntitlements;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Le Premium d'un membre d'équipe, lu chez identity ({@code GetUserEntitlementsQuery}). */
@Component
@SecondaryAdapter
public class MemberPremiumAdapter implements MemberPremiumPort {

    private final QueryGateway queryGateway;

    public MemberPremiumAdapter(QueryGateway queryGateway) {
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
