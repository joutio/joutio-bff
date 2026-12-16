package com.joutio.bff.player.application.port.in;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Synchroniser la présence d'un joueur chez le service player avec ses sessions BFF. */
@PrimaryPort
public interface SyncPlayerPresenceUseCase {

    /** Envoie l'état de présence correspondant aux sessions ouvertes du joueur. */
    void sync(PlayerIdentifier playerId);
}
