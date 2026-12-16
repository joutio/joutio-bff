package com.joutio.bff.session.application.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.event.types.DomainEvent;

/** Les faits de domaine du contexte session, publiés aux autres contextes du BFF (player, room). */
@SecondaryPort
public interface SessionEventPort {

    void publish(DomainEvent fact);
}
