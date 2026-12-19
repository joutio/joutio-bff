package com.joutio.bff.topic.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le Premium d'un membre d'équipe d'un sujet, chez identity. */
@SecondaryPort
public interface MemberPremiumPort {

    /** Le Premium effectif du joueur, tel qu'identity le juge. */
    CompletableFuture<Boolean> premium(UserIdentifier userId);
}
