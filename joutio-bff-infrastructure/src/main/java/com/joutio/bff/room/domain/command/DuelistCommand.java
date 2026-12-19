package com.joutio.bff.room.domain.command;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * Les commandes du duelliste : le joueur connecté lance un duel sur un sujet, à l'instant où il le demande. Chacune
 * porte le duelliste (son Premium compris), le sujet et l'instant ; le duelliste les juge et rédige la commande de
 * matchmaking.
 */
public sealed interface DuelistCommand {

    SessionPlayer duelist();

    TopicIdentifier topicId();

    Instant at();

    /** Le duelliste, tel que matchmaking le nomme. */
    default PlayerIdentifier duelistId() {
        return new PlayerIdentifier(duelist().userId().value());
    }

    /** Un défi ({@code create-challenge}), ou une revanche quand une partie d'origine est nommée. */
    @Command
    record CreateChallengeCommand(SessionPlayer duelist,
                                  PlayerIdentifier opponentId,
                                  TopicIdentifier topicId,
                                  @Nullable GameIdentifier sourceGameId,
                                  Instant at) implements DuelistCommand {
    }

    /** Un salon partagé par lien ({@code create-room}). */
    @Command
    record CreateSharedRoomCommand(SessionPlayer duelist,
                                   TopicIdentifier topicId,
                                   Instant at) implements DuelistCommand {
    }

    /** Une salle contre le bot ({@code create-bot-room}), à la difficulté choisie, {@code NORMAL} sans choix. */
    @Command
    record CreateBotRoomCommand(SessionPlayer duelist,
                                TopicIdentifier topicId,
                                BotDifficulty difficulty,
                                Instant at) implements DuelistCommand {

        public CreateBotRoomCommand(SessionPlayer duelist,
                                    TopicIdentifier topicId,
                                    @Nullable BotDifficulty difficulty,
                                    Instant at) {
            this.duelist = duelist;
            this.topicId = topicId;
            this.difficulty = Objects.requireNonNullElse(difficulty, BotDifficulty.NORMAL);
            this.at = at;
        }
    }

    /** L'entrée en recherche d'un adversaire ({@code enter-matchmaking}). */
    @Command
    record EnterMatchmakingCommand(SessionPlayer duelist,
                                   TopicIdentifier topicId,
                                   Instant at) implements DuelistCommand {
    }
}
