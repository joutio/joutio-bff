package com.joutio.bff.session.infrastructure.out.event;

import com.joutio.bff.session.application.port.out.SessionEventPort;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.event.types.DomainEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Les événements des sessions en événements d'application Spring, reçus en synchrone par les autres contextes. */
@Component
@SecondaryAdapter
public class SessionEventAdapter implements SessionEventPort {

    private final ApplicationEventPublisher publisher;

    public SessionEventAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(DomainEvent event) {
        publisher.publishEvent(event);
    }
}
