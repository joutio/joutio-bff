package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.room.domain.command.EnterMatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code enter-matchmaking}. */
public record EnterMatchmakingRequest(@NotBlank String topicId) {

    public EnterMatchmakingCommand toCommand(String playerId) {
        return new EnterMatchmakingCommand(new PlayerIdentifier(playerId), new TopicIdentifier(topicId));
    }
}
