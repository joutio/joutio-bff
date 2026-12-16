package com.joutio.bff.account.application.service;

import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.application.port.in.ConfirmAccountDeletionUseCase;
import com.joutio.bff.account.application.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAuthPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Suppression de compte : demande du code OTP à identity (REST, flux d'authentification), puis commande
 * {@code delete-account} du catalogue, préparée par la vérification du code. Identity et les autres services terminent
 * le nettoyage via l'événement {@code UserAccountDeletedEvent}.
 */
@Service
public class AccountDeletionService implements RequestAccountDeletionCodeUseCase, ConfirmAccountDeletionUseCase {

    private static final Logger logger = LoggerFactory.getLogger(AccountDeletionService.class);
    private static final Duration DELETION_WAIT = Duration.ofSeconds(5);
    private static final Duration POLL = Duration.ofMillis(100);

    private final IdentityAuthPort identityAuth;
    private final IdentityAccountPort identityAccounts;

    public AccountDeletionService(IdentityAuthPort identityAuth, IdentityAccountPort identityAccounts) {
        this.identityAuth = identityAuth;
        this.identityAccounts = identityAccounts;
    }

    @Override
    public CompletableFuture<Void> requestDeletionCode(UserIdentifier userId) {
        return email(userId).thenCompose(email -> {
            if (email == null) {
                return CompletableFuture.completedFuture(null);
            }
            return identityAuth.requestAccountDeletionCode(email);
        });
    }

    @Override
    public CompletableFuture<UserCommand.DeleteAccountCommand> confirm(ConfirmAccountDeletionCommand command) {
        return email(command.userId())
                .thenCompose(email -> {
                    if (email == null) {
                        throw BffError.INVALID_ACCOUNT_DELETION_CODE.problem();
                    }
                    return identityAuth.verifyAccountDeletionCode(email, command.code());
                })
                .thenApply(_ -> new UserCommand.DeleteAccountCommand(
                        command.userId(),
                        new AccountDeletionIdentifier(UUID.randomUUID().toString()),
                        Instant.now()));
    }

    @Override
    public CompletableFuture<Void> awaitDeleted(UserIdentifier userId) {
        return awaitDeletionProjected(userId, System.nanoTime() + DELETION_WAIT.toNanos());
    }

    private CompletableFuture<@Nullable EmailAddress> email(UserIdentifier userId) {
        return account(userId).thenApply(UserAccount::email);
    }

    /** Relit le statut toutes les {@code POLL} jusqu'à {@code DELETED} ou l'échéance, sans bloquer de thread. */
    private CompletableFuture<Void> awaitDeletionProjected(UserIdentifier userId, long deadline) {
        return account(userId)
                .handle((account, failure) -> failure == null && account.status() == AccountStatus.DELETED)
                .thenCompose(deleted -> {
                    if (deleted) {
                        return CompletableFuture.completedFuture(null);
                    }
                    if (System.nanoTime() >= deadline) {
                        logger.warn("Account deletion projection not observed within {} ms for user {}",
                                DELETION_WAIT.toMillis(),
                                userId.value());
                        return CompletableFuture.completedFuture(null);
                    }
                    return CompletableFuture.supplyAsync(() -> null,
                                    CompletableFuture.delayedExecutor(POLL.toMillis(), TimeUnit.MILLISECONDS))
                            .thenCompose(_ -> awaitDeletionProjected(userId, deadline));
                });
    }

    /** Le compte, ou {@code UserNotFoundProblem} pour un compte qu'identity ne connaît pas. */
    private CompletableFuture<UserAccount> account(UserIdentifier userId) {
        return identityAccounts.account(userId).thenApply(account -> {
            if (account == null) {
                throw new UserProblems.UserNotFoundProblem(userId);
            }
            return account;
        });
    }
}
