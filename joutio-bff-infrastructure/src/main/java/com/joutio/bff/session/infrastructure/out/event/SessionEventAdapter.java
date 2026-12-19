package com.joutio.bff.session.infrastructure.out.event;

import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Les événements de session en événements Spring, reçus en synchrone par les adaptateurs {@code in/event} des autres
 * contextes (player, room), qui les transmettent à leur handler d'application.
 */
@Component
@SecondaryAdapter
public class SessionEventAdapter implements SessionEventPort {

    private final ApplicationEventPublisher publisher;

    public SessionEventAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(PlayerSessionsEvent event) {
        publisher.publishEvent(event);
    }
}
