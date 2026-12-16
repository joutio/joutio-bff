package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.notification.domain.command.NotificationPreferenceCommand.DisableNotificationCategoryCommand;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code disable-notification-category}. */
public record DisableNotificationCategoryRequest(@NotNull NotificationCategory category) {

    public DisableNotificationCategoryCommand toCommand(String userId) {
        return DisableNotificationCategoryCommand.of(
                new PlayerIdentifier(userId),
                category,
                Instant.now());
    }
}
