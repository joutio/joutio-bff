package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir la session d'une connexion STOMP. */
@PrimaryPort
public interface OpenSessionUseCase {

    /** Ouvre la session ; une session déjà ouverte ne change rien. Rend le joueur. */
    PlayerIdentifier open(OpenSessionCommand command);
}
