package com.joutio.bff.session.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Maintenance technique des sessions : bail de l'instance, sessions des instances expirées ou d'une incarnation précédente. */
@PrimaryPort
public interface MaintainSessionsUseCase {

    /** Renouvelle le bail de l'instance courante. */
    void heartbeat();

    /** Ferme les sessions des instances dont le bail est expiré. */
    void closeAbandoned();

    /** Ferme les sessions laissées par une incarnation précédente de l'instance courante. */
    void closePreviousIncarnation();
}
