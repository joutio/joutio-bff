package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.Objects;

/** Une session s'est abonnée à un canal de présence. */
public record ChannelSubscribed(PlayerIdentifier playerId,
                                SessionIdentifier sessionId,
                                SessionChannel channel) implements DomainEvent {

    public ChannelSubscribed {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
    }
}
