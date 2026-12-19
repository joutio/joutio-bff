package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** La publication des événements de session aux autres contextes du BFF (player, room). */
@SecondaryPort
public interface SessionEventPort {

    void publish(PlayerSessionsEvent event);
}
