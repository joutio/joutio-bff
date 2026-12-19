package com.joutio.bff.room.infrastructure.in.event;

import com.joutio.bff.room.application.handler.event.SessionEventHandler;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Transmet les événements de session publiés en événements Spring au {@link SessionEventHandler} de room. */
@Component("roomSessionEventListener")
@PrimaryAdapter
public class SessionEventListener {

    private final SessionEventHandler handler;

    public SessionEventListener(SessionEventHandler handler) {
        this.handler = handler;
    }

    @EventListener
    public void on(ChannelSubscribedEvent event) {
        handler.on(event);
    }

    @EventListener
    public void on(ChannelUnsubscribedEvent event) {
        handler.on(event);
    }

    @EventListener
    public void on(SessionClosedEvent event) {
        handler.on(event);
    }
}
