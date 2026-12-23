package com.joutio.bff.action.challenge;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.matchmaking.domain.command.ChallengeCommand.IssueChallengeCommand;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Corps de {@code POST /api/challenges} : {@code gameId}, la partie terminée d'origine d'une revanche. */
public record IssueChallengeRequest(@NotBlank @Size(max = 255) String topicId,
                                    @NotBlank @Size(max = 255) String opponentId,
                                    @Nullable @Size(max = 255) String gameId) {

    public IssueChallengeCommand toCommand(ChallengeIdentifier challengeId, SessionPlayer challenger) {
        return new IssueChallengeCommand(
                challengeId,
                new PlayerIdentifier(challenger.userId().value()),
                new PlayerIdentifier(opponentId),
                new TopicIdentifier(topicId),
                OptionalTextRules.of(gameId, GameIdentifier::new));
    }
}
