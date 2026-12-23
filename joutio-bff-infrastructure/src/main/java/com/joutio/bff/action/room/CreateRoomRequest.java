package com.joutio.bff.action.room;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code POST /api/rooms}.
 *
 * @param difficulty niveau du bot d'un entraînement ({@code NORMAL} par défaut, décidé par matchmaking) ; refusé pour
 *                   un salon partagé
 */
public record CreateRoomRequest(@NotBlank @Size(max = 255) String topicId,
                                @NotNull NewRoomType type,
                                @Nullable BotDifficulty difficulty) {

    /** Seul un entraînement a un niveau de bot. */
    @AssertTrue(message = "difficulty is only for a BOT room")
    public boolean isDifficultyOnlyForBot() {
        return difficulty == null || type == NewRoomType.BOT;
    }

    public RoomCommand toCommand(RoomIdentifier roomId, SessionPlayer initiator) {
        PlayerIdentifier initiatorId = new PlayerIdentifier(initiator.userId().value());
        TopicIdentifier topic = new TopicIdentifier(topicId);
        return switch (type) {
            case SHARED -> new RoomCommand.CreateSharedRoomCommand(roomId, topic, initiatorId);
            case BOT -> new RoomCommand.CreateBotRoomCommand(roomId, topic, initiatorId, difficulty);
        };
    }
}
