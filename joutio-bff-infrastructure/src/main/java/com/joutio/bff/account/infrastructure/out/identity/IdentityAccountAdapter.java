package com.joutio.bff.account.infrastructure.out.identity;

import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Le compte par les bus d'Axon. La suppression suit le pattern d'Axon pour lire ses propres écritures : l'abonnement à
 * {@code GetUserQuery} s'ouvre avant la commande, puis on attend la première valeur, initiale ou poussée par la
 * projection d'identity, au statut {@code DELETED}.
 */
@Component
@SecondaryAdapter
public class IdentityAccountAdapter implements IdentityAccountPort {

    private static final Logger logger = LoggerFactory.getLogger(IdentityAccountAdapter.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final QueryGateway queryGateway;
    private final CommandGateway commandGateway;
    private final Duration timeout;

    @Autowired
    public IdentityAccountAdapter(QueryGateway queryGateway, CommandGateway commandGateway) {
        this(queryGateway, commandGateway, TIMEOUT);
    }

    IdentityAccountAdapter(QueryGateway queryGateway, CommandGateway commandGateway, Duration timeout) {
        this.queryGateway = queryGateway;
        this.commandGateway = commandGateway;
        this.timeout = timeout;
    }

    @Override
    public CompletableFuture<UserAccount> account(UserIdentifier userId) {
        return queryGateway.query(
                new UserQuery.GetUserQuery(userId),
                QueryResponseTypes.instanceOf(UserAccount.class));
    }

    @Override
    public CompletableFuture<Void> delete(UserCommand.DeleteAccountCommand command) {
        SubscriptionQueryResult<UserAccount, UserAccount> account = queryGateway.subscriptionQuery(
                new UserQuery.GetUserQuery(command.userId()),
                QueryResponseTypes.instanceOf(UserAccount.class),
                QueryResponseTypes.instanceOf(UserAccount.class));
        return commandGateway.send(command)
                .thenCompose(_ -> account.initialResult()
                        .concatWith(account.updates())
                        .filter(projected -> projected.status() == AccountStatus.DELETED)
                        .next()
                        .timeout(timeout, Mono.fromRunnable(() -> logger.warn(
                                "Account deletion of {} not projected within {}", command.userId(), timeout)))
                        .then()
                        .toFuture())
                .whenComplete((_, _) -> account.cancel());
    }
}
