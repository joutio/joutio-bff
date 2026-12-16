package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Un salon partagé par lien ({@code create-room}) : le premier qui entre devient l'adversaire. */
@Command
public record CreateSharedRoomCommand(PlayerIdentifier initiatorId, TopicIdentifier topicId) {
}
