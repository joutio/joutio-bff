package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.in.MarkPlayerOfflineUseCase;
import com.joutio.bff.player.application.port.in.MarkPlayerOnlineUseCase;
import com.joutio.bff.player.application.port.out.PlayerPresencePort;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.jmolecules.ddd.annotation.Service;

/** La présence d'un joueur chez le service player : en ligne, hors ligne. */
@Service
public class PlayerPresenceService implements MarkPlayerOnlineUseCase, MarkPlayerOfflineUseCase {

    private final PlayerPresencePort presence;

    public PlayerPresenceService(PlayerPresencePort presence) {
        this.presence = presence;
    }

    @Override
    public void markOnline(MarkPlayerOnlineCommand command) {
        presence.markOnline(command);
    }

    @Override
    public void markOffline(MarkPlayerOfflineCommand command) {
        presence.markOffline(command);
    }
}
