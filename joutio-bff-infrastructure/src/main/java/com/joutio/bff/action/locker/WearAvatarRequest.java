package com.joutio.bff.action.locker;

import com.joutio.player.domain.command.PlayerLockerCommand.WearAvatarCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.AvatarTraits;
import com.joutio.player.domain.model.PlayerAvatar;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Corps de {@code PUT /api/me/locker/avatar} : un style et ses attributs DiceBear (aucun : le style nu). */
public record WearAvatarRequest(@NotNull AvatarStyle style, @Nullable Map<String, String> traits) {

    public WearAvatarCommand toCommand(PlayerIdentifier playerId) {
        AvatarTraits worn = AvatarTraits.none();
        if (traits != null) {
            worn = new AvatarTraits(traits);
        }
        return WearAvatarCommand.of(playerId, new PlayerAvatar(style, worn));
    }
}
