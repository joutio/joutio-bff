package com.joutio.bff.player.application.port.in;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Vérifier qu'aucun blocage ne sépare deux joueurs, dans un sens ou dans l'autre. */
@PrimaryPort
public interface CheckPlayerBlockUseCase {

    /** Refuse par un problème générique ({@code player:unavailable}) si l'un a bloqué l'autre. */
    CompletableFuture<Void> requireNotBlocked(PlayerIdentifier playerId, PlayerIdentifier otherId);
}
