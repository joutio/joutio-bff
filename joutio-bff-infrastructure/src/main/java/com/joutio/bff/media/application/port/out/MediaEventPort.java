package com.joutio.bff.media.application.port.out;

import com.joutio.bff.media.domain.event.MediaAssetEvent;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** La publication des événements des images déposées aux autres contextes du BFF. */
@SecondaryPort
public interface MediaEventPort {

    void publish(MediaAssetEvent event);
}
