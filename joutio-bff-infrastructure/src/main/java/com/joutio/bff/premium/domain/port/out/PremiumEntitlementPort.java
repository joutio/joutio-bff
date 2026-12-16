package com.joutio.bff.premium.domain.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le droit Premium d'un compte, tel que identity le juge. */
@SecondaryPort
public interface PremiumEntitlementPort {

    /** Le Premium effectif (accordé, non échu, compte actif), relu à chaque appel. */
    CompletableFuture<Boolean> premium(UserIdentifier userId);
}
