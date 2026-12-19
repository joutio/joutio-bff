package com.joutio.bff.account.application.service;

import com.joutio.bff.account.application.port.in.AwaitAccountDeletionUseCase;
import com.joutio.bff.account.application.port.in.ConfirmAccountDeletionUseCase;
import com.joutio.bff.account.application.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAuthPort;
import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import com.joutio.bff.account.domain.model.AwaitAccountDeletionQuery;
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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Suppression de compte : demande du code OTP à identity (REST, flux d'authentification), puis commande
 * {@code delete-account} du catalogue, préparée par la vérification du code. Identity et les autres services terminent
 * le nettoyage via l'événement {@code UserAccountDeletedEvent}.
 */
@Service
public class AccountDeletionService implements RequestAccountDeletionCodeUseCase,
        ConfirmAccountDeletionUseCase,
        AwaitAccountDeletionUseCase {

    private static final Logger logger = LoggerFactory.getLogger(AccountDeletionService.class);
    private static final Duration POLL = Duration.ofMillis(100);
    /** Relectures du statut, toutes les {@code POLL}, pendant 5 s au plus. */
    private static final int MAX_POLLS = 50;

    private final IdentityAuthPort identityAuth;
    private final IdentityAccountPort identityAccounts;

    public AccountDeletionService(IdentityAuthPort identityAuth, IdentityAccountPort identityAccounts) {
        this.identityAuth = identityAuth;
        this.identityAccounts = identityAccounts;
    }

    @Override
    public CompletableFuture<Void> requestDeletionCode(RequestAccountDeletionCodeCommand command) {
        return email(command.userId()).thenCompose(email -> {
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
                        command.at()));
    }

    @Override
    public CompletableFuture<Void> awaitDeleted(AwaitAccountDeletionQuery query) {
        return awaitDeletionProjected(query.userId(), MAX_POLLS);
    }

    private CompletableFuture<@Nullable EmailAddress> email(UserIdentifier userId) {
        return account(userId).thenApply(UserAccount::email);
    }

    /** Relit le statut toutes les {@code POLL} jusqu'à {@code DELETED} ou la dernière relecture, sans bloquer de thread. */
    private CompletableFuture<Void> awaitDeletionProjected(UserIdentifier userId, int pollsLeft) {
        return account(userId)
                .handle((account, failure) -> failure == null && account.status() == AccountStatus.DELETED)
                .thenCompose(deleted -> {
                    if (deleted) {
                        return CompletableFuture.completedFuture(null);
                    }
                    if (pollsLeft == 0) {
                        logger.warn("Account deletion projection not observed within {} ms for user {}",
                                POLL.multipliedBy(MAX_POLLS).toMillis(),
                                userId.value());
                        return CompletableFuture.completedFuture(null);
                    }
                    return CompletableFuture.supplyAsync(() -> null,
                                    CompletableFuture.delayedExecutor(POLL.toMillis(), TimeUnit.MILLISECONDS))
                            .thenCompose(_ -> awaitDeletionProjected(userId, pollsLeft - 1));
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
