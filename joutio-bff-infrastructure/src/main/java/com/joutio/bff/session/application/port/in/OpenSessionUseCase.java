package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir la session d'une connexion STOMP. */
@PrimaryPort
public interface OpenSessionUseCase {

    /** Enregistre la session et met le joueur en ligne. */
    void open(SessionIdentifier sessionId, PlayerIdentifier playerId);
}
