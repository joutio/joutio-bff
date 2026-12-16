package com.joutio.bff.catalog.application.port.in;

import com.joutio.bff.catalog.domain.model.QueryTarget;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Optional;

/** Résoudre une destination STOMP en ressource du catalogue. */
@PrimaryPort
public interface ResolveQueryUseCase {

    /** La ressource servie sur cette destination exacte (préfixe + clé sans {@code /}). */
    Optional<QueryTarget> resolve(String destination);
}
