package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.room.domain.command.EnterMatchmakingCommand;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code enter-matchmaking}. */
public record EnterMatchmakingRequest(@NotBlank String topicId) {

    public EnterMatchmakingCommand toCommand(SessionPlayer player) {
        return new EnterMatchmakingCommand(player, new TopicIdentifier(topicId));
    }
}
