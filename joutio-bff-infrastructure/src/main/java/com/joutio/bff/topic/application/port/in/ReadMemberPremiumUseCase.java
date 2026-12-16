package com.joutio.bff.topic.application.port.in;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le Premium effectif d'un membre d'équipe ajouté ou promu : theme vérifie qu'un administrateur l'a. */
@PrimaryPort
public interface ReadMemberPremiumUseCase {

    /** Le Premium effectif du joueur, tel qu'identity le juge, lu sans bloquer. */
    CompletableFuture<Boolean> premium(UserIdentifier memberId);
}
