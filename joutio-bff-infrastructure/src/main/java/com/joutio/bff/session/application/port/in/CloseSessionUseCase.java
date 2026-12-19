package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.PlayerSessionsCommand.CloseSessionCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer une session déconnectée une fois sa grâce échue. */
@PrimaryPort
public interface CloseSessionUseCase {

    /** Ferme la session si sa grâce est échue ; sinon, ou pour une session inconnue, ne change rien. */
    PlayerIdentifier close(CloseSessionCommand command);
}
