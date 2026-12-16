package com.joutio.bff.presence.domain.port.in;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer une session STOMP partie (après la grâce de déconnexion). */
@PrimaryPort
public interface ClosePresenceSessionUseCase {

    /**
     * Ferme chacune des portées de la session : hors ligne à la dernière session du joueur, sortie {@code OFFLINE} à
     * sa dernière session dans un salon.
     */
    void close(PresenceSessionIdentifier sessionId);
}
