package com.joutio.bff.room.domain.command;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Le joueur connecté cherche un adversaire sur un sujet ({@code enter-matchmaking}). */
@Command
public record EnterMatchmakingCommand(SessionPlayer player, TopicIdentifier topicId) {

    /** Le joueur qui cherche, tel que matchmaking le nomme. */
    public PlayerIdentifier playerId() {
        return new PlayerIdentifier(player.userId().value());
    }
}
