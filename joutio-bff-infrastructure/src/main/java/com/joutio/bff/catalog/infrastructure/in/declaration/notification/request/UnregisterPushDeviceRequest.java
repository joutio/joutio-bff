package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.notification.domain.command.PushDeviceCommand.UnregisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.InstallationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unregister-push-device}. */
public record UnregisterPushDeviceRequest(@NotBlank String installationId) {

    public UnregisterPushDeviceCommand toCommand(String userId) {
        return UnregisterPushDeviceCommand.of(
                new PlayerIdentifier(userId),
                new InstallationIdentifier(installationId),
                Instant.now());
    }
}
