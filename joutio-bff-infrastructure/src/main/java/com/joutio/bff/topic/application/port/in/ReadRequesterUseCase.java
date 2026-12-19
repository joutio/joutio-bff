package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.model.ReadRequesterQuery;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le demandeur signé du joueur connecté, qui accompagne une commande ou une lecture de theme. */
@PrimaryPort
public interface ReadRequesterUseCase {

    /** Le demandeur, avec le Premium du joueur ; un administrateur en staff. */
    CompletableFuture<Requester> requester(ReadRequesterQuery query);
}
