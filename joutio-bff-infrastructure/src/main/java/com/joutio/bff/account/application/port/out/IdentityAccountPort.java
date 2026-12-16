package com.joutio.bff.account.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le compte tel qu'identity le sert à l'instant, en une lecture. */
@SecondaryPort
public interface IdentityAccountPort {

    /** Le compte, ou {@code null} pour un compte inconnu. */
    CompletableFuture<UserAccount> account(UserIdentifier userId);
}
