package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.PushDeviceCommand.RegisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.InstallationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.PushPlatform;
import com.joutio.notification.domain.model.PushToken;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Corps de {@code register-push-device} : l'installation de l'app mobile et son jeton Expo. */
public record RegisterPushDeviceRequest(@NotBlank @Pattern(regexp = "[a-zA-Z0-9-]{16,64}") String installationId,
                                        @NotBlank @Size(max = PushToken.MAX_LENGTH) String token,
                                        @NotNull PushPlatform platform) {

    public RegisterPushDeviceCommand toCommand(SessionPlayer player) {
        return RegisterPushDeviceCommand.of(
                new PlayerIdentifier(player.userId().value()),
                new InstallationIdentifier(installationId),
                new PushToken(token),
                platform,
                Instant.now());
    }
}
