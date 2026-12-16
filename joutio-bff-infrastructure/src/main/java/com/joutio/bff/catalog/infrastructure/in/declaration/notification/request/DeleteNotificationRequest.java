package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code delete-notification}. */
public record DeleteNotificationRequest(@NotBlank String notificationId) {

    public NotificationCommand.DeleteNotificationCommand toCommand(SessionPlayer player) {
        return new NotificationCommand.DeleteNotificationCommand(
                new NotificationIdentifier(notificationId),
                new PlayerIdentifier(player.userId().value()),
                Instant.now());
    }
}
