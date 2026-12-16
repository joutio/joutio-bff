package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.util.Objects;

/** Abonner une session à un canal de présence. */
@Command
public record SubscribeChannelCommand(PlayerIdentifier playerId,
                                      SessionIdentifier sessionId,
                                      SessionChannel channel) {

    public SubscribeChannelCommand {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
    }
}
