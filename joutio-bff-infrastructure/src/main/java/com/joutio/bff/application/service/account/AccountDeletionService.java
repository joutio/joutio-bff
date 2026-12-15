package com.joutio.bff.application.service.account;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.domain.port.out.IdentityAuthPort;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

/**
 * Suppression de compte : demande du code OTP à identity (REST, flux d'authentification), puis commande
 * {@code delete-account} du catalogue, préparée par la vérification du code. L'identité et les autres services terminent le nettoyage via l'événement
 * {@code UserAccountDeletedEvent}.
 */
@Component
@Service
public class AccountDeletionService {

    private static final Logger logger = LoggerFactory.getLogger(AccountDeletionService.class);
    private static final Duration DELETION_WAIT = Duration.ofSeconds(5);
    private static final Duration POLL = Duration.ofMillis(100);

    private final IdentityAuthPort identityAuth;
    private final QueryGateway queryGateway;

    public AccountDeletionService(IdentityAuthPort identityAuth, QueryGateway queryGateway) {
        this.identityAuth = identityAuth;
        this.queryGateway = queryGateway;
    }

    public CompletableFuture<Void> requestCode(String userId) {
        return email(userId).thenCompose(email -> email == null
                ? CompletableFuture.completedFuture(null)
                : identityAuth.requestAccountDeletionCode(email));
    }

    /** La commande de suppression, une fois le code vérifié par identity ({@code delete-account}). */
    public CompletableFuture<UserCommand.DeleteAccountCommand> command(String userId, String code) {
        return email(userId)
                .thenCompose(email -> {
                    if (email == null) {
                        throw BffError.INVALID_ACCOUNT_DELETION_CODE.problem();
                    }
                    return identityAuth.verifyAccountDeletionCode(email, code);
                })
                .exceptionally(failure -> {
                    if (causeOf(failure) instanceof IdentityAuthPort.AccountDeletionCodeRejected) {
                        throw BffError.INVALID_ACCOUNT_DELETION_CODE.problem();
                    }
                    throw failure instanceof CompletionException completion ? completion : new CompletionException(failure);
                })
                .thenApply(_ -> new UserCommand.DeleteAccountCommand(
                        new UserIdentifier(userId),
                        new AccountDeletionIdentifier(UUID.randomUUID().toString()),
                        Instant.now()));
    }

    /**
     * Après la commande : une réinscription avec le même e-mail ne doit pas retrouver l'ancien compte encore
     * {@code ACTIVE} dans la projection d'identity ; on attend (brièvement) le statut {@code DELETED}.
     */
    public CompletableFuture<Void> awaitDeleted(String userId) {
        return awaitDeletionProjected(userId, System.nanoTime() + DELETION_WAIT.toNanos());
    }

    /** E-mail du compte. */
    private CompletableFuture<String> email(String userId) {
        return user(userId)
                .thenApply(user -> user.email().value());
    }

    /** Relit le statut toutes les {@code POLL} jusqu'à {@code DELETED} ou l'échéance, sans bloquer de thread. */
    private CompletableFuture<Void> awaitDeletionProjected(String userId, long deadline) {
        return user(userId)
                .handle((user, failure) -> failure == null && user.status() == AccountStatus.DELETED)
                .thenCompose(deleted -> {
                    if (deleted) {
                        return CompletableFuture.completedFuture(null);
                    }
                    if (System.nanoTime() >= deadline) {
                        logger.warn("Account deletion projection not observed within {} ms for user {}",
                                DELETION_WAIT.toMillis(), userId);
                        return CompletableFuture.completedFuture(null);
                    }
                    return CompletableFuture.supplyAsync(() -> null,
                                    CompletableFuture.delayedExecutor(POLL.toMillis(), TimeUnit.MILLISECONDS))
                            .thenCompose(_ -> awaitDeletionProjected(userId, deadline));
                });
    }

    /** Le compte, ou {@code UserNotFoundProblem} : {@code GetUserQuery} répond {@code null} pour un compte inconnu. */
    private CompletableFuture<UserAccount> user(String userId) {
        UserIdentifier id = new UserIdentifier(userId);
        return queryGateway.query(new UserQuery.GetUserQuery(id), QueryResponseTypes.instanceOf(UserAccount.class))
                .thenApply(user -> {
                    if (user == null) {
                        throw new UserProblems.UserNotFoundProblem(id);
                    }
                    return user;
                });
    }

    private static Throwable causeOf(Throwable failure) {
        return failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
    }
}
