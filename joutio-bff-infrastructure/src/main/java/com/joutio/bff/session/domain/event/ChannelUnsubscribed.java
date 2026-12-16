package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.Objects;

/** Une session s'est désabonnée d'un canal de présence. */
public record ChannelUnsubscribed(PlayerIdentifier playerId,
                                  SessionIdentifier sessionId,
                                  SessionChannel channel) implements DomainEvent {

    public ChannelUnsubscribed {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
    }
}
