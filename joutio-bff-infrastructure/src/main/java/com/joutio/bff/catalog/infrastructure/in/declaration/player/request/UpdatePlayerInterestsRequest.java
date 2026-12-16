package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerInterestsCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.InterestCode;
import com.joutio.player.domain.model.PlayerInterests;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

/** Corps de {@code update-interests} : univers ordonnés, le premier est le principal ; trois au plus, sans doublon (player). */
public record UpdatePlayerInterestsRequest(@NotNull List<TopicCategory> interests) {

    public UpdatePlayerInterestsCommand toCommand(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        List<InterestCode> codes = interests.stream()
                .map(category -> new InterestCode(category.name()))
                .toList();
        return UpdatePlayerInterestsCommand.of(playerId, playerId, new PlayerInterests(codes), Instant.now());
    }
}
