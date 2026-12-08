package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.event.NotificationEvent;
import com.joutio.notification.domain.event.NotificationInboxEvent;
import com.joutio.notification.domain.model.Notification;
import com.joutio.notification.domain.model.NotificationInbox;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Inbox (notification) : la boîte ({@code notification-inbox}, non-lues) et chaque notification ({@code notification},
 * clé {@code joueur:notificationId}) en ressources, et les commandes de l'inbox. La page elle-même est une lecture REST
 * relue à l'ouverture ({@code GET /api/notifications}), chaque ligne suivie ensuite par sa requête. Le destinataire seul agit sur une notification :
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
    Query<NotificationInbox, NotificationInboxEvent> notificationInbox() {
        return Query.events("notification-inbox", NotificationQuery.GetNotificationInboxQuery::new,
                        NotificationInbox.class, NotificationInbox::version, NotificationInboxEvent.class)
                .access(Access.SELF);
    }

    @Bean
    Query<Notification, NotificationEvent> notification() {
        return Query.events("notification", NotificationQuery.GetNotificationQuery::new, Notification.class,
                        Notification::version, NotificationEvent.class)
                .access(Access.VIEWER);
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
