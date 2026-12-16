package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code read-notification}. */
public record MarkNotificationReadRequest(@NotBlank String notificationId) {

    public NotificationCommand.MarkNotificationReadCommand toCommand(SessionPlayer player) {
        return new NotificationCommand.MarkNotificationReadCommand(
                new NotificationIdentifier(notificationId),
                new PlayerIdentifier(player.userId().value()),
                Instant.now());
    }
}
