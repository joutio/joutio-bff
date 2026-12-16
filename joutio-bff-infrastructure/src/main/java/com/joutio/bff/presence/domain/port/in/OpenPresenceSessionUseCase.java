package com.joutio.bff.presence.domain.port.in;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir la session de présence d'une connexion STOMP. */
@PrimaryPort
public interface OpenPresenceSessionUseCase {

    /** Compte la session ; le joueur passe en ligne à sa première. */
    void open(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId);
}
