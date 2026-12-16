package com.joutio.bff.account.infrastructure.out.identity;

import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Le compte par le bus de requêtes ({@code GetUserQuery}, {@code null} pour un compte inconnu). */
@Component
@SecondaryAdapter
public class IdentityAccountAdapter implements IdentityAccountPort {

    private final QueryGateway queryGateway;

    public IdentityAccountAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<UserAccount> account(UserIdentifier userId) {
        return queryGateway.query(
                new UserQuery.GetUserQuery(userId),
                QueryResponseTypes.instanceOf(UserAccount.class));
    }
}
