package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.EnableNotificationCategoryCommand;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code enable-notification-category}. */
public record EnableNotificationCategoryRequest(@NotNull NotificationCategory category) {

    public EnableNotificationCategoryCommand toCommand(SessionPlayer player) {
        return EnableNotificationCategoryCommand.of(
                new PlayerIdentifier(player.userId().value()),
                category,
                Instant.now());
    }
}
