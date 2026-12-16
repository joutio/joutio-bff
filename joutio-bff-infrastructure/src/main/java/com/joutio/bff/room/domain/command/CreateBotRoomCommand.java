package com.joutio.bff.room.domain.command;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Une salle du joueur connecté contre le bot ({@code create-bot-room}), à la difficulté choisie, {@code NORMAL} sans choix. */
@Command
public record CreateBotRoomCommand(SessionPlayer initiator, TopicIdentifier topicId, BotDifficulty difficulty) {

    public CreateBotRoomCommand(SessionPlayer initiator,
                                TopicIdentifier topicId,
                                @Nullable BotDifficulty difficulty) {
        this.initiator = initiator;
        this.topicId = topicId;
        this.difficulty = Objects.requireNonNullElse(difficulty, BotDifficulty.NORMAL);
    }

    /** L'initiateur de la salle, tel que matchmaking le nomme. */
    public PlayerIdentifier initiatorId() {
        return new PlayerIdentifier(initiator.userId().value());
    }
}
