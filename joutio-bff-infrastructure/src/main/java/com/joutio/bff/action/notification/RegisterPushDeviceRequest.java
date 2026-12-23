package com.joutio.bff.action.notification;

import com.joutio.notification.domain.command.PushDeviceCommand.RegisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.InstallationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.PushPlatform;
import com.joutio.notification.domain.model.PushToken;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/me/push-devices/{installationId}} : le jeton Expo de l'installation et sa plateforme. */
public record RegisterPushDeviceRequest(@NotBlank @Size(max = PushToken.MAX_LENGTH) String token,
                                        @NotNull PushPlatform platform) {

    public RegisterPushDeviceCommand toCommand(PlayerIdentifier playerId, InstallationIdentifier installationId) {
        return RegisterPushDeviceCommand.of(playerId, installationId, new PushToken(token), platform);
    }
}
