package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code create-room} : un salon partagé par lien. */
public record CreateSharedRoomRequest(@NotBlank String topicId) {

    public CreateSharedRoomCommand toCommand(SessionPlayer duelist, Instant at) {
        return new CreateSharedRoomCommand(duelist, new TopicIdentifier(topicId), at);
    }
}
