package com.joutio.bff.session.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Les comptes suivis des joueurs actifs : identity pousse le compte entier à chaque changement. */
@SecondaryPort
public interface ActiveAccountPort {

    /** Immédiat si le compte est déjà suivi, sinon dès sa valeur initiale ; {@code null} pour un compte inconnu. */
    CompletableFuture<UserAccount> current(UserIdentifier userId);
}
