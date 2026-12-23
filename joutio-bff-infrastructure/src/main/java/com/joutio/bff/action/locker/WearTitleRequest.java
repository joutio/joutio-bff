package com.joutio.bff.action.locker;

import com.joutio.player.domain.command.PlayerLockerCommand.WearTitleCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code PUT /api/me/locker/title} : le sujet et le palier du titre à porter. */
public record WearTitleRequest(@NotBlank String topicId, @NotBlank String tier) {

    public WearTitleCommand toCommand(PlayerIdentifier playerId) {
        return WearTitleCommand.of(playerId, new EquippedTitle(new TopicIdentifier(topicId), new TitleTier(tier)));
    }
}
