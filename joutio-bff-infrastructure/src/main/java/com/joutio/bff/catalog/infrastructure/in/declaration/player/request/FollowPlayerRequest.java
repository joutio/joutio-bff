package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.command.PlayerFollowCommand.FollowPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code follow-player} : le joueur visé. */
public record FollowPlayerRequest(@NotBlank String userId) {

    public FollowPlayerCommand toCommand(String followerId) {
        return FollowPlayerCommand.of(
                new PlayerIdentifier(followerId),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
