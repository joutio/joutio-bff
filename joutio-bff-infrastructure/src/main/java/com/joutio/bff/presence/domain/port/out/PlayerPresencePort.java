package com.joutio.bff.presence.domain.port.out;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;

/** La présence du joueur chez player : en ligne à sa première session, hors ligne à sa dernière. Sans attente. */
@SecondaryPort
public interface PlayerPresencePort {

    void markOnline(PlayerIdentifier playerId, Instant at);

    void markOffline(PlayerIdentifier playerId, Instant at);
}
