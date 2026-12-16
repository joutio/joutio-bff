package com.joutio.bff.session.domain.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir la session d'une connexion STOMP. */
@PrimaryPort
public interface OpenSessionUseCase {

    /** Compte la session ; le joueur passe en ligne à sa première. */
    void open(SessionIdentifier sessionId, PlayerIdentifier playerId);
}
