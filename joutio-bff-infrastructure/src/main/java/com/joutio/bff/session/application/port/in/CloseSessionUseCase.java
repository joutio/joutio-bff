package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer une session STOMP partie (après la grâce de déconnexion). */
@PrimaryPort
public interface CloseSessionUseCase {

    /** Supprime la session ; le joueur passe hors ligne si c'était sa dernière. */
    void close(SessionIdentifier sessionId);
}
