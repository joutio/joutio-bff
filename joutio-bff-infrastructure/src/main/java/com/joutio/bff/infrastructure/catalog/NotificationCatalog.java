package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.model.UnreadNotificationsResponse;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Inbox (notification) : le compteur de non-lues en ressource, et les commandes de l'inbox. La page elle-même est une
 * lecture REST relue à l'ouverture ({@code GET /api/notifications}). Le destinataire seul agit sur une notification :
 * l'agrégat le vérifie.
 */
@Configuration(proxyBeanMethods = false)
public class NotificationCatalog {

    /** Corps des commandes d'une notification. */
    public record NotificationCommandRequest(@NotBlank String notificationId) {
    }

    /** Corps de {@code set-notification-preference}. */
    public record NotificationPreferenceRequest(@NotNull NotificationCategory category, boolean enabled) {
    }

    @Bean
    Query<UnreadNotificationsResponse, UnreadNotificationsResponse> unreadNotifications() {
        return Query.of("unread-notifications", NotificationQuery.GetUnreadNotificationsQuery::new,
                        UnreadNotificationsResponse.class, UnreadNotificationsResponse::version)
                .access(Access.SELF);
    }

    @Bean
    Command<NotificationCommandRequest> readNotification() {
        return Command.of("read-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.MarkNotificationReadCommand(body.notificationId(), user));
    }

    @Bean
    Command<NotificationCommandRequest> unreadNotification() {
        return Command.of("unread-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.MarkNotificationUnreadCommand(body.notificationId(), user));
    }

    @Bean
    Command<NotificationCommandRequest> deleteNotification() {
        return Command.of("delete-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.DeleteNotificationCommand(body.notificationId(), user));
    }

    @Bean
    Command<Void> readAllNotifications() {
        return Command.of("read-all-notifications", NotificationCommand.MarkAllNotificationsReadCommand::new);
    }

    @Bean
    Command<Void> deleteAllNotifications() {
        return Command.of("delete-all-notifications", NotificationCommand.DeleteAllNotificationsCommand::new);
    }

    @Bean
    Command<NotificationPreferenceRequest> setNotificationPreference() {
        return Command.of("set-notification-preference", NotificationPreferenceRequest.class,
                (user, body) -> new NotificationCommand.UpdateNotificationPreferenceCommand(user, body.category(),
                        body.enabled()));
    }
}
