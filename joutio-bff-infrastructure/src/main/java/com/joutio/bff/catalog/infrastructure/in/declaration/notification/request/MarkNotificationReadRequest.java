package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code read-notification}. */
public record MarkNotificationReadRequest(@NotBlank String notificationId) {

    public NotificationCommand.MarkNotificationReadCommand toCommand(String userId) {
        return new NotificationCommand.MarkNotificationReadCommand(
                new NotificationIdentifier(notificationId),
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
