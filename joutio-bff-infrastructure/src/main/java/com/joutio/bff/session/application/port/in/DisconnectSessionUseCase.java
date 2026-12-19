package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Constater la perte de la connexion d'une session : elle entre dans sa grâce. */
@PrimaryPort
public interface DisconnectSessionUseCase {

    /** Déconnecte la session ; une session inconnue ou déjà déconnectée ne change rien. */
    PlayerIdentifier disconnect(DisconnectSessionCommand command);
}
