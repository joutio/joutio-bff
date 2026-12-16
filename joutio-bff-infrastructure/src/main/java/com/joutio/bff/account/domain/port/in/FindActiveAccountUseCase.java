package com.joutio.bff.account.domain.port.in;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le compte d'un joueur actif sur ce pod, tenu à jour par identity (suspension, suppression, Premium). */
@PrimaryPort
public interface FindActiveAccountUseCase {

    /** Immédiat si le compte est déjà suivi, sinon dès sa valeur initiale ; {@code null} si identity ne le connaît pas. */
    CompletableFuture<UserAccount> current(UserIdentifier userId);
}
