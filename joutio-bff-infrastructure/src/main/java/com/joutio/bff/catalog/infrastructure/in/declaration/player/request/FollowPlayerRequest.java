package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerFollowCommand.FollowPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code follow-player} : le joueur visé. */
public record FollowPlayerRequest(@NotBlank String userId) {

    public FollowPlayerCommand toCommand(SessionPlayer follower) {
        return FollowPlayerCommand.of(
                follower.playerId(),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
