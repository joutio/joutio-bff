package com.joutio.bff.application.handler.event;

import com.joutio.bff.application.service.media.MediaService;
import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/** Efface les médias personnels d'un compte supprimé. */
@Component
@ProcessingGroup("account-deletion-bff")
public class AccountDeletionHandler {

    private final MediaService mediaService;

    public AccountDeletionHandler(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @EventHandler
    public void on(UserAccountDeletedEvent event) {
        mediaService.deleteAllForUser(event.userId().value());
    }
}
