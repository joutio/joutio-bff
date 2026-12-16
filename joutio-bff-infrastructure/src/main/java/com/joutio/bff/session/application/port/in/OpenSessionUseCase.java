package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.OpenSessionCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir la session d'une connexion STOMP. */
@PrimaryPort
public interface OpenSessionUseCase {

    /** Enregistre la session pour le joueur. */
    void open(OpenSessionCommand command);
}
