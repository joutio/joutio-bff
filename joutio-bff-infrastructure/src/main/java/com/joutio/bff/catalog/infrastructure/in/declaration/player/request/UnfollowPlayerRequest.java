package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerFollowCommand.UnfollowPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unfollow-player} : le joueur visé. */
public record UnfollowPlayerRequest(@NotBlank String userId) {

    public UnfollowPlayerCommand toCommand(SessionPlayer follower) {
        return UnfollowPlayerCommand.of(
                follower.playerId(),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
