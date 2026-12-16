package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.room.domain.command.CreateSharedRoomCommand;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code create-room} : un salon partagé par lien. */
public record CreateSharedRoomRequest(@NotBlank String topicId) {

    public CreateSharedRoomCommand toCommand(SessionPlayer initiator) {
        return new CreateSharedRoomCommand(initiator, new TopicIdentifier(topicId));
    }
}
