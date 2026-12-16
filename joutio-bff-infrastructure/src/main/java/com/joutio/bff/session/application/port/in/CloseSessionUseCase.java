package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.CloseSessionCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer une session STOMP partie (après la grâce de déconnexion, ou maintenance). */
@PrimaryPort
public interface CloseSessionUseCase {

    /** Ferme la session ; une session inconnue ne produit aucun effet. */
    void close(CloseSessionCommand command);
}
