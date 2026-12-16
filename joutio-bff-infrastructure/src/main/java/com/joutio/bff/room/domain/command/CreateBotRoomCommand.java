package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Une salle contre le bot ({@code create-bot-room}), à la difficulté choisie, {@code NORMAL} sans choix. */
@Command
public record CreateBotRoomCommand(PlayerIdentifier initiatorId, TopicIdentifier topicId, BotDifficulty difficulty) {

    public CreateBotRoomCommand(PlayerIdentifier initiatorId,
                                TopicIdentifier topicId,
                                @Nullable BotDifficulty difficulty) {
        this.initiatorId = initiatorId;
        this.topicId = topicId;
        this.difficulty = Objects.requireNonNullElse(difficulty, BotDifficulty.NORMAL);
    }
}
