package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.room.domain.command.CreateSharedRoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code create-room} : un salon partagé par lien. */
public record CreateSharedRoomRequest(@NotBlank String topicId) {

    public CreateSharedRoomCommand toCommand(String initiatorId) {
        return new CreateSharedRoomCommand(new PlayerIdentifier(initiatorId), new TopicIdentifier(topicId));
    }
}
