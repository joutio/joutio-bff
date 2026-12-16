package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code cancel-matchmaking}. */
public record CancelMatchmakingRequest(@NotBlank String ticketId) {

    /** Le joueur annule son ticket. */
    public MatchmakingCommand.CancelMatchmakingCommand toCommand(SessionPlayer player) {
        return new MatchmakingCommand.CancelMatchmakingCommand(
                new MatchmakingIdentifier(ticketId),
                new PlayerIdentifier(player.userId().value()),
                MatchmakingCancelReason.PLAYER_CANCELLED,
                Instant.now());
    }
}
