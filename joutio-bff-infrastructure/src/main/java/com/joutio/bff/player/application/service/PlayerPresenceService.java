package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.in.SyncPlayerPresenceUseCase;
import com.joutio.bff.player.application.port.out.PlayerPresencePort;
import com.joutio.bff.session.application.port.in.CheckPlayerSessionsUseCase;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * La présence chez player est une conséquence des sessions du BFF : le contexte player écoute les faits de session et
 * traduit l'état « le joueur a encore une session ouverte » en commande de présence.
 */
@Service
public class PlayerPresenceService implements SyncPlayerPresenceUseCase {

    private final CheckPlayerSessionsUseCase sessions;
    private final PlayerPresencePort presence;
    private final Clock clock;

    public PlayerPresenceService(CheckPlayerSessionsUseCase sessions, PlayerPresencePort presence, Clock clock) {
        this.sessions = sessions;
        this.presence = presence;
        this.clock = clock;
    }

    @Override
    public void sync(PlayerIdentifier playerId) {
        Instant now = clock.instant();
        if (sessions.hasSessions(playerId)) {
            presence.markOnline(playerId, now);
        } else {
            presence.markOffline(playerId, now);
        }
    }
}
