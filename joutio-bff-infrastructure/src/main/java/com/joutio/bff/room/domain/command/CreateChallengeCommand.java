package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Un défi lancé à un joueur sur un sujet ({@code create-challenge}) ; une revanche porte la partie terminée d'origine. */
@Command
public record CreateChallengeCommand(
        PlayerIdentifier challengerId,
        PlayerIdentifier opponentId,
        TopicIdentifier topicId,
        @Nullable GameIdentifier sourceGameId) {
}
