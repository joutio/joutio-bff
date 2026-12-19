package com.joutio.bff.media.infrastructure.out.event;

import com.joutio.bff.media.application.port.out.MediaEventPort;
import com.joutio.bff.media.domain.event.MediaAssetEvent;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Les événements des images déposées, publiés en événements Spring aux autres contextes du BFF. */
@Component
@SecondaryAdapter
public class MediaEventAdapter implements MediaEventPort {

    private final ApplicationEventPublisher publisher;

    public MediaEventAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(MediaAssetEvent event) {
        publisher.publishEvent(event);
    }
}
