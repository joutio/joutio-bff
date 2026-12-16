package com.joutio.bff.session.application.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.event.types.DomainEvent;

/** Les événements des sessions, publiés aux autres contextes du BFF (room). */
@SecondaryPort
public interface SessionEventPort {

    void publish(DomainEvent event);
}
