package com.joutio.bff.player.application.port.out;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;

/** La présence du joueur chez le service player (idempotente). Sans attente. */
@SecondaryPort
public interface PlayerPresencePort {

    void markOnline(PlayerIdentifier playerId, Instant at);

    void markOffline(PlayerIdentifier playerId, Instant at);
}
