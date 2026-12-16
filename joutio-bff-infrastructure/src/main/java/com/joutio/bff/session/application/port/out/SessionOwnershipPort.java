package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.domain.model.SessionReference;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

/**
 * La propriété technique des sessions par les instances du BFF : bail de l'instance courante et sessions des instances
 * expirées ou d'une incarnation précédente. Le vocabulaire de pod reste dans l'adaptateur.
 */
@SecondaryPort
public interface SessionOwnershipPort {

    /** Renouvelle le bail de l'instance courante. */
    void heartbeat();

    /** Les sessions des instances dont le bail est expiré. */
    List<SessionReference> abandonedSessions();

    /** Les sessions déjà ouvertes au nom de l'instance courante avant son démarrage. */
    List<SessionReference> previousIncarnationSessions();
}
