package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.Objects;

/** Une session STOMP s'est ouverte pour ce joueur. */
public record SessionOpened(PlayerIdentifier playerId, SessionIdentifier sessionId) implements DomainEvent {

    public SessionOpened {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
    }
}
