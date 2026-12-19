package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code create-challenge} : {@code gameId}, la partie terminée d'origine d'une revanche. */
public record CreateChallengeRequest(@NotBlank @Size(max = 255) String topicId,
                                     @NotBlank @Size(max = 255) String opponentId,
                                     @Nullable @Size(max = 255) String gameId) {

    public CreateChallengeCommand toCommand(SessionPlayer duelist, Instant at) {
        return new CreateChallengeCommand(
                duelist,
                new PlayerIdentifier(opponentId),
                new TopicIdentifier(topicId),
                OptionalTextRules.of(gameId, GameIdentifier::new),
                at);
    }
}
