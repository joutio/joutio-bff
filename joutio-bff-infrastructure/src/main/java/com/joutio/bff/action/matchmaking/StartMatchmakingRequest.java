package com.joutio.bff.action.matchmaking;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code POST /api/matchmakings} : le sujet du duel cherché. */
public record StartMatchmakingRequest(@NotBlank @Size(max = 255) String topicId) {

    public MatchmakingCommand.StartMatchmakingCommand toCommand(MatchmakingIdentifier matchmakingId,
                                                                SessionPlayer player) {
        return new MatchmakingCommand.StartMatchmakingCommand(matchmakingId,
                new PlayerIdentifier(player.userId().value()), new TopicIdentifier(topicId));
    }
}
