package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code enter-matchmaking}. */
public record EnterMatchmakingRequest(@NotBlank String topicId) {

    public EnterMatchmakingCommand toCommand(SessionPlayer duelist, Instant at) {
        return new EnterMatchmakingCommand(duelist, new TopicIdentifier(topicId), at);
    }
}
