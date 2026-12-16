package com.joutio.bff.premium.domain.port.in;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le droit Premium effectif d'un joueur (le demandeur, un membre d'équipe, le créateur d'un sujet). */
@PrimaryPort
public interface ReadPremiumUseCase {

    CompletableFuture<Boolean> premium(UserIdentifier userId);
}
