package com.joutio.bff.player.infrastructure.in.event;

import com.joutio.bff.player.application.port.in.SyncPlayerPresenceUseCase;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.event.SessionOpened;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Les faits de session qui changent la présence du joueur : le contexte player lit l'état courant des sessions et en
 * déduit la commande de présence à envoyer au service player.
 */
@Component
@PrimaryAdapter
public class SessionEventListener {

    private final SyncPlayerPresenceUseCase presence;

    public SessionEventListener(SyncPlayerPresenceUseCase presence) {
        this.presence = presence;
    }

    @EventListener
    public void on(SessionOpened event) {
        presence.sync(event.playerId());
    }

    @EventListener
    public void on(SessionClosed event) {
        presence.sync(event.playerId());
    }
}
