package com.joutio.bff.session.domain.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer une session STOMP partie (après la grâce de déconnexion). */
@PrimaryPort
public interface CloseSessionUseCase {

    /**
     * Ferme chacune des portées de la session : hors ligne à la dernière session du joueur, sortie {@code OFFLINE} à
     * sa dernière session dans une salle.
     */
    void close(SessionIdentifier sessionId);
}
