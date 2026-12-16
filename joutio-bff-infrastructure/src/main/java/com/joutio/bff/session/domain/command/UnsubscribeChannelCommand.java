package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.util.Objects;

/** Désabonner une session d'un canal de présence. */
@Command
public record UnsubscribeChannelCommand(PlayerIdentifier playerId,
                                        SessionIdentifier sessionId,
                                        SessionChannel channel) {

    public UnsubscribeChannelCommand {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
    }
}
