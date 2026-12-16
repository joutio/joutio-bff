package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.util.Objects;

/** Ouvrir la session STOMP d'un joueur. */
@Command
public record OpenSessionCommand(PlayerIdentifier playerId, SessionIdentifier sessionId) {

    public OpenSessionCommand {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
    }
}
