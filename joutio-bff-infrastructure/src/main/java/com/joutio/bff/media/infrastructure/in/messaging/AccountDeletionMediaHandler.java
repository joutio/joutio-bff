package com.joutio.bff.media.infrastructure.in.messaging;

import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.application.port.in.PurgeUploaderMediaUseCase;
import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.stereotype.Component;

/** Écoute la suppression d'un compte chez identity et efface les médias personnels du compte. */
@Component
@PrimaryAdapter
@ProcessingGroup("account-deletion-bff")
public class AccountDeletionMediaHandler {

    private final PurgeUploaderMediaUseCase purgeUploaderMedia;

    public AccountDeletionMediaHandler(PurgeUploaderMediaUseCase purgeUploaderMedia) {
        this.purgeUploaderMedia = purgeUploaderMedia;
    }

    @EventHandler
    public void on(UserAccountDeletedEvent event) {
        purgeUploaderMedia.purge(new PurgeUploaderMediaCommand(event.userId()));
    }
}
