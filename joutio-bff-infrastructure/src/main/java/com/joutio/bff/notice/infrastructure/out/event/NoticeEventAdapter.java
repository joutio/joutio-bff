package com.joutio.bff.notice.infrastructure.out.event;

import com.joutio.bff.notice.application.port.out.NoticeEventPort;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Les événements des notifications de contenu, publiés en événements Spring aux autres contextes du BFF. */
@Component
@SecondaryAdapter
public class NoticeEventAdapter implements NoticeEventPort {

    private final ApplicationEventPublisher publisher;

    public NoticeEventAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(ContentNoticeEvent event) {
        publisher.publishEvent(event);
    }
}
