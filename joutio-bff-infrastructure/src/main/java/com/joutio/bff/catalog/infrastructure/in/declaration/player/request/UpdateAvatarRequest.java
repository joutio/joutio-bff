package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.player.domain.command.UpdateAvatarCommand;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.player.domain.model.AvatarOptions;
import org.jspecify.annotations.Nullable;

/** Corps de {@code update-avatar} : {@code avatarOptions} absent ou vide, l'avatar par défaut. */
public record UpdateAvatarRequest(@Nullable String avatarOptions) {

    public UpdateAvatarCommand toCommand(SessionPlayer player) {
        return new UpdateAvatarCommand(
                player,
                OptionalTextRules.of(avatarOptions, AvatarOptions::new));
    }
}
