package com.joutio.bff.account.infrastructure.out.identity;

import com.joutio.identity.domain.command.UserCommand.DeleteAccountCommand;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** La suppression répond une fois projetée par identity : abonnement ouvert avant la commande, fermé après. */
@SuppressWarnings("unchecked")
class IdentityAccountAdapterTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final DeleteAccountCommand DELETE = new DeleteAccountCommand(USER, new AccountDeletionIdentifier("deletion-1"));
    private static final Duration TIMEOUT = Duration.ofMillis(300);

    private final QueryGateway queries = mock(QueryGateway.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final IdentityAccountAdapter adapter = new IdentityAccountAdapter(queries, commands, TIMEOUT);
    private final Sinks.Many<UserAccount> updates = Sinks.many().unicast().onBackpressureBuffer();
    private final AtomicBoolean cancelled = new AtomicBoolean();

    IdentityAccountAdapterTest() {
        when(queries.subscriptionQuery(eq(new UserQuery.GetUserQuery(USER)), any(ResponseType.class),
                any(ResponseType.class)))
                .thenAnswer(_ -> new DefaultSubscriptionQueryResult<>(Mono.just(account(AccountStatus.ACTIVE)),
                        updates.asFlux(), () -> cancelled.compareAndSet(false, true)));
    }

    @Test
    void subscribes_before_deleting_then_answers_once_the_deletion_is_projected() throws Exception {
        when(commands.send(DELETE)).thenReturn(CompletableFuture.completedFuture(null));

        CompletableFuture<Void> deleted = adapter.delete(DELETE);

        InOrder order = inOrder(queries, commands);
        order.verify(queries).subscriptionQuery(eq(new UserQuery.GetUserQuery(USER)), any(ResponseType.class),
                any(ResponseType.class));
        order.verify(commands).send(DELETE);
        assertThat(deleted).isNotDone();

        updates.tryEmitNext(account(AccountStatus.DELETED));
        deleted.get(1, TimeUnit.SECONDS);
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_refused_deletion_fails_and_closes_the_subscription() {
        when(commands.send(DELETE)).thenReturn(CompletableFuture.failedFuture(
                new CommandExecutionException("refused", null)));

        assertThatThrownBy(() -> adapter.delete(DELETE).join()).hasCauseInstanceOf(CommandExecutionException.class);
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_late_projection_gives_up_after_the_timeout() throws Exception {
        when(commands.send(DELETE)).thenReturn(CompletableFuture.completedFuture(null));

        adapter.delete(DELETE).get(1, TimeUnit.SECONDS);

        assertThat(cancelled).isTrue();
    }

    private static UserAccount account(AccountStatus status) {
        return new UserAccount(USER, new EmailAddress("user@joutio.dev"), Set.of(), Instant.EPOCH, status,
                null, null, null, null, null, 0);
    }
}
