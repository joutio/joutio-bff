package com.joutio.bff.notice.application.port.out;

import com.joutio.bff.notice.domain.event.ContentNoticeEvent;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** La publication des événements des notifications de contenu aux autres contextes du BFF. */
@SecondaryPort
public interface NoticeEventPort {

    void publish(ContentNoticeEvent event);
}
