package com.joutio.bff.account.application.service;

import com.joutio.bff.account.application.port.in.DeleteAccountUseCase;
import com.joutio.bff.account.application.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAuthPort;
import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Suppression de compte : demande du code OTP à identity (REST, flux d'authentification), puis, le code vérifié par
 * identity, la commande de suppression, attendue jusqu'à sa projection. Identity et les autres services terminent le
 * nettoyage via l'événement {@code UserAccountDeletedEvent}.
 */
@Service
public class AccountDeletionService implements RequestAccountDeletionCodeUseCase, DeleteAccountUseCase {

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
    public CompletableFuture<Void> delete(ConfirmAccountDeletionCommand command) {
        return email(command.userId())
                .thenCompose(email -> {
                    if (email == null) {
                        throw BffError.INVALID_ACCOUNT_DELETION_CODE.problem();
                    }
                    return identityAuth.verifyAccountDeletionCode(email, command.code());
                })
                .thenCompose(_ -> identityAccounts.delete(new UserCommand.DeleteAccountCommand(
                        command.userId(),
                        new AccountDeletionIdentifier(UUID.randomUUID().toString()))));
    }

    private CompletableFuture<@Nullable EmailAddress> email(UserIdentifier userId) {
        return account(userId).thenApply(UserAccount::email);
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
