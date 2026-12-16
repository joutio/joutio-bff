package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.room.domain.command.CreateBotRoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

/** Corps de {@code create-bot-room} : difficulté optionnelle, {@code NORMAL} par défaut (commande). */
public record CreateBotRoomRequest(@NotBlank String topicId, @Nullable BotDifficulty difficulty) {

    public CreateBotRoomCommand toCommand(String initiatorId) {
        return new CreateBotRoomCommand(
                new PlayerIdentifier(initiatorId),
                new TopicIdentifier(topicId),
                difficulty);
    }
}
