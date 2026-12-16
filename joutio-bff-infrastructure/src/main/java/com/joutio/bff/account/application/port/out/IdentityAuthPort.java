package com.joutio.bff.account.application.port.out;

import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.model.EmailAddress;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Surface d'authentification d'identity, limitée aux codes OTP de suppression de compte. */
@SecondaryPort
public interface IdentityAuthPort {

    CompletableFuture<Void> requestAccountDeletionCode(EmailAddress email);

    /**
     * Échoue en {@code BffError.INVALID_ACCOUNT_DELETION_CODE} si identity refuse le code (absent, expiré, déjà utilisé,
     * trop de tentatives).
     */
    CompletableFuture<Void> verifyAccountDeletionCode(EmailAddress email, AccountDeletionCode code);
}
