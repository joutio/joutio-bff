package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.DisableNotificationCategoryCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.EnableNotificationCategoryCommand;
import com.joutio.notification.domain.event.NotificationEvent;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.notification.domain.query.NotificationInboxEvent;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

/**
 * Inbox (notification) : la boîte ({@code notification-inbox}, non-lues) et chaque notification ({@code notification},
 * clé {@code joueur:notificationId}) en ressources, et les commandes de l'inbox. La page elle-même est une lecture REST
 * relue à l'ouverture ({@code GET /api/notifications}), chaque ligne suivie ensuite par sa requête. Le destinataire
 * seul agit sur une notification : l'agrégat le vérifie.
 */
@Configuration(proxyBeanMethods = false)
public class NotificationCatalog {

    /** Corps des commandes d'une notification. */
    public record NotificationCommandRequest(@NotBlank String notificationId) {
    }

    /** Corps de {@code enable-notification-category} et {@code disable-notification-category}. */
    public record NotificationCategoryRequest(@NotNull NotificationCategory category) {
    }

    @Bean
    Query<NotificationInbox, NotificationInboxEvent> notificationInbox() {
        return Query.events("notification-inbox",
                        key -> new NotificationQuery.GetNotificationInboxQuery(new PlayerIdentifier(key)),
                        NotificationInbox.class,
                        NotificationInbox::version,
                        NotificationInboxEvent.class)
                .access(Access.SELF);
    }

    @Bean
    Query<Notification, NotificationEvent> notification() {
        return Query.events("notification",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new NotificationQuery.GetNotificationQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new NotificationIdentifier(pair.second()));
                        },
                        Notification.class,
                        Notification::version,
                        NotificationEvent.class)
                .access(Access.VIEWER);
    }

    @Bean
    Command<NotificationCommandRequest> readNotification() {
        return Command.of("read-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.MarkNotificationReadCommand(
                        new NotificationIdentifier(body.notificationId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    @Bean
    Command<NotificationCommandRequest> unreadNotification() {
        return Command.of("unread-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.MarkNotificationUnreadCommand(
                        new NotificationIdentifier(body.notificationId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    @Bean
    Command<NotificationCommandRequest> deleteNotification() {
        return Command.of("delete-notification", NotificationCommandRequest.class,
                (user, body) -> new NotificationCommand.DeleteNotificationCommand(
                        new NotificationIdentifier(body.notificationId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    @Bean
    Command<Void> readAllNotifications() {
        return Command.of("read-all-notifications",
                user -> new NotificationCommand.MarkAllNotificationsReadCommand(new PlayerIdentifier(user), Instant.now()));
    }

    @Bean
    Command<Void> deleteAllNotifications() {
        return Command.of("delete-all-notifications",
                user -> new NotificationCommand.DeleteAllNotificationsCommand(new PlayerIdentifier(user), Instant.now()));
    }

    /** Un fait seulement si l'état change. */
    @Bean
    Command<NotificationCategoryRequest> enableNotificationCategory() {
        return Command.of("enable-notification-category", NotificationCategoryRequest.class,
                (user, body) -> EnableNotificationCategoryCommand.of(
                        new PlayerIdentifier(user),
                        body.category(),
                        Instant.now()));
    }

    /** Couper {@code ACCOUNT} est refusé par notification. */
    @Bean
    Command<NotificationCategoryRequest> disableNotificationCategory() {
        return Command.of("disable-notification-category", NotificationCategoryRequest.class,
                (user, body) -> DisableNotificationCategoryCommand.of(
                        new PlayerIdentifier(user),
                        body.category(),
                        Instant.now()));
    }
}
