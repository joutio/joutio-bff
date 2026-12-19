package com.joutio.bff.player.infrastructure.in.event;

import com.joutio.bff.player.application.handler.event.SessionEventHandler;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Transmet les événements de session publiés en événements Spring au {@link SessionEventHandler} de player. */
@Component("playerSessionEventListener")
@PrimaryAdapter
public class SessionEventListener {

    private final SessionEventHandler handler;

    public SessionEventListener(SessionEventHandler handler) {
        this.handler = handler;
    }

    @EventListener
    public void on(SessionOpenedEvent event) {
        handler.on(event);
    }

    @EventListener
    public void on(SessionClosedEvent event) {
        handler.on(event);
    }
}
