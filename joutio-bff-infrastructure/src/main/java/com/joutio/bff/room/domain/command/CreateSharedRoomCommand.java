package com.joutio.bff.room.domain.command;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Un salon partagé par lien par le joueur connecté ({@code create-room}) : le premier qui entre devient l'adversaire. */
@Command
public record CreateSharedRoomCommand(SessionPlayer initiator, TopicIdentifier topicId) {

    /** L'initiateur du salon, tel que matchmaking le nomme. */
    public PlayerIdentifier initiatorId() {
        return new PlayerIdentifier(initiator.userId().value());
    }
}
