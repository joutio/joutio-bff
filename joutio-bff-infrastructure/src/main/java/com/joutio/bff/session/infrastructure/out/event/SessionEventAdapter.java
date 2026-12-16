package com.joutio.bff.session.infrastructure.out.event;

import com.joutio.bff.session.application.port.out.SessionEventPort;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.event.types.DomainEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Les faits de domaine de session en événements Spring, reçus en synchrone par les autres contextes (player, room). */
@Component
@SecondaryAdapter
public class SessionEventAdapter implements SessionEventPort {

    private final ApplicationEventPublisher publisher;

    public SessionEventAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(DomainEvent fact) {
        publisher.publishEvent(fact);
    }
}
