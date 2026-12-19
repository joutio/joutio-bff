package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.AbandonExpiredHostsCommand;
import com.joutio.bff.session.domain.command.AbandonHostCommand;
import com.joutio.bff.session.domain.command.RenewHostLeaseCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Maintenance des sessions par instance : bail de l'instance, sessions d'une instance qui ne les porte plus. */
@PrimaryPort
public interface MaintainSessionsUseCase {

    /** Renouvelle le bail de l'instance. */
    void renew(RenewHostLeaseCommand command);

    /** Ferme les sessions portées par l'instance (incarnation précédente au démarrage, ou arrêt). */
    void abandon(AbandonHostCommand command);

    /** Ferme les sessions des instances dont le bail est expiré. */
    void abandonExpired(AbandonExpiredHostsCommand command);
}
