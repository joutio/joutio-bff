package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code create-bot-room} : difficulté optionnelle, {@code NORMAL} par défaut (commande). */
public record CreateBotRoomRequest(@NotBlank String topicId, @Nullable BotDifficulty difficulty) {

    public CreateBotRoomCommand toCommand(SessionPlayer duelist, Instant at) {
        return new CreateBotRoomCommand(
                duelist,
                new TopicIdentifier(topicId),
                difficulty,
                at);
    }
}
