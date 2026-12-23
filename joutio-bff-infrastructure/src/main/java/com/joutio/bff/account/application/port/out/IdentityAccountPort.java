package com.joutio.bff.account.application.port.out;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le compte chez identity : sa lecture, et sa suppression. */
@SecondaryPort
public interface IdentityAccountPort {

    /** Le compte, ou {@code null} pour un compte inconnu. */
    CompletableFuture<UserAccount> account(UserIdentifier userId);

    /**
     * Supprime le compte, puis rend la main une fois la suppression projetée par identity (au plus 5 s, journalisé
     * au-delà). Un refus de la commande échoue le futur.
     */
    CompletableFuture<Void> delete(UserCommand.DeleteAccountCommand command);
}
