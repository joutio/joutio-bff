package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unread-notification}. */
public record MarkNotificationUnreadRequest(@NotBlank String notificationId) {

    public NotificationCommand.MarkNotificationUnreadCommand toCommand(SessionPlayer player) {
        return new NotificationCommand.MarkNotificationUnreadCommand(
                new NotificationIdentifier(notificationId),
                new PlayerIdentifier(player.userId().value()),
                Instant.now());
    }
}
