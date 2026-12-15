package com.joutio.bff.domain.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Surface d'authentification d'identity, limitée aux codes OTP de suppression de compte. */
@SecondaryPort
public interface IdentityAuthPort {

    CompletableFuture<Void> requestAccountDeletionCode(String email);

    /** Échoue avec {@link AccountDeletionCodeRejected} si identity refuse le code. */
    CompletableFuture<Void> verifyAccountDeletionCode(String email, String code);

    /** Code absent, expiré, déjà utilisé ou trop de tentatives. */
    final class AccountDeletionCodeRejected extends RuntimeException {
        public AccountDeletionCodeRejected() {
            super("Invalid account deletion code");
        }
    }
}
