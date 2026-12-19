package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.AbandonExpiredHostsCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer les sessions des instances dont le bail est expiré. */
@PrimaryPort
public interface AbandonExpiredHostsUseCase {

    void abandonExpired(AbandonExpiredHostsCommand command);
}
