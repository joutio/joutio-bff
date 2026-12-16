package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Un joueur cherche un adversaire sur un sujet ({@code enter-matchmaking}). */
@Command
public record EnterMatchmakingCommand(PlayerIdentifier playerId, TopicIdentifier topicId) {
}
