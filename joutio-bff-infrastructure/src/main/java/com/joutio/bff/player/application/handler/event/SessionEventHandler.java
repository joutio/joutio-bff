package com.joutio.bff.player.application.handler.event;

import com.joutio.bff.player.application.port.in.MarkPlayerOfflineUseCase;
import com.joutio.bff.player.application.port.in.MarkPlayerOnlineUseCase;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.jmolecules.event.annotation.DomainEventHandler;

/**
 * Les événements de session qui changent la présence du joueur : sa première session ouverte le passe en ligne, la
 * fermeture de sa dernière session le passe hors ligne.
 */
public class SessionEventHandler {

    private final MarkPlayerOnlineUseCase online;
    private final MarkPlayerOfflineUseCase offline;

    public SessionEventHandler(MarkPlayerOnlineUseCase online, MarkPlayerOfflineUseCase offline) {
        this.online = online;
        this.offline = offline;
    }

    @DomainEventHandler
    public void on(SessionOpenedEvent event) {
        if (event.openSessions() == 1) {
            online.markOnline(MarkPlayerOnlineCommand.of(event.playerId(), event.openedAt()));
        }
    }

    @DomainEventHandler
    public void on(SessionClosedEvent event) {
        if (event.openSessions() == 0) {
            offline.markOffline(MarkPlayerOfflineCommand.of(event.playerId(), event.closedAt()));
        }
    }
}
