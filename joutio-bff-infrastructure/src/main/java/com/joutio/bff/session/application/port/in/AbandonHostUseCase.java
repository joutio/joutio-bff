package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.AbandonHostCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer les sessions portées par une instance (son incarnation précédente au démarrage, ou à l'arrêt). */
@PrimaryPort
public interface AbandonHostUseCase {

    void abandon(AbandonHostCommand command);
}
