package com.joutio.bff.catalog.infrastructure.in.declaration.notification;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.PairKey;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.DeleteNotificationRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.DisableNotificationCategoryRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.EnableNotificationCategoryRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.MarkNotificationReadRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.MarkNotificationUnreadRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.RegisterPushDeviceRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.SearchNotificationsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.notification.request.UnregisterPushDeviceRequest;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.notification.domain.query.NotificationQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

/**
 * Inbox (notification) : la boîte ({@code notification-inbox}, non-lues) et chaque notification ({@code notification},
 * clé {@code joueur:notificationId}) en ressources, et les commandes de l'inbox. La page elle-même est une lecture
 * ponctuelle relue à l'ouverture ({@code notifications}), chaque ligne suivie ensuite par sa requête. Le destinataire
 * seul agit sur une notification : l'agrégat le vérifie. Les appareils inscrits au push Expo sont portés par les
 * préférences du joueur.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class NotificationCatalog {

    @Bean
    SubscribableQueryDeclaration<NotificationInbox> notificationInbox() {
        return SubscribableQueryDeclaration.of("notification-inbox",
                        key -> new NotificationQuery.GetNotificationInboxQuery(new PlayerIdentifier(key)),
                        NotificationInbox.class)
                .access(Access.SELF);
    }

    @Bean
    SubscribableQueryDeclaration<Notification> notification() {
        return SubscribableQueryDeclaration.of("notification",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new NotificationQuery.GetNotificationQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new NotificationIdentifier(pair.second()));
                        },
                        Notification.class)
                .access(Access.VIEWER);
    }

    @Bean
    CommandDeclaration<MarkNotificationReadRequest> readNotification() {
        return CommandDeclaration.of("read-notification", MarkNotificationReadRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<MarkNotificationUnreadRequest> unreadNotification() {
        return CommandDeclaration.of("unread-notification", MarkNotificationUnreadRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<DeleteNotificationRequest> deleteNotification() {
        return CommandDeclaration.of("delete-notification", DeleteNotificationRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<Void> readAllNotifications() {
        return CommandDeclaration.of("read-all-notifications",
                session -> new NotificationCommand.MarkAllNotificationsReadCommand(new PlayerIdentifier(session.userId().value()), Instant.now()));
    }

    @Bean
    CommandDeclaration<Void> deleteAllNotifications() {
        return CommandDeclaration.of("delete-all-notifications",
                session -> new NotificationCommand.DeleteAllNotificationsCommand(new PlayerIdentifier(session.userId().value()), Instant.now()));
    }

    /** Un fait seulement si l'état change. */
    @Bean
    CommandDeclaration<EnableNotificationCategoryRequest> enableNotificationCategory() {
        return CommandDeclaration.of("enable-notification-category", EnableNotificationCategoryRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Couper {@code ACCOUNT} est refusé par notification. */
    @Bean
    CommandDeclaration<DisableNotificationCategoryRequest> disableNotificationCategory() {
        return CommandDeclaration.of("disable-notification-category", DisableNotificationCategoryRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Une installation n'appartient qu'à un joueur : notification la retire à son titulaire précédent. */
    @Bean
    CommandDeclaration<RegisterPushDeviceRequest> registerPushDevice() {
        return CommandDeclaration.of("register-push-device", RegisterPushDeviceRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Sans effet si l'installation n'est pas celle du joueur. */
    @Bean
    CommandDeclaration<UnregisterPushDeviceRequest> unregisterPushDevice() {
        return CommandDeclaration.of("unregister-push-device", UnregisterPushDeviceRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Une page de la boîte, la plus récente d'abord ; la pastille est {@code notification-inbox}. */
    @Bean
    QueryDeclaration<SearchNotificationsRequest> notifications() {
        return QueryDeclaration.page("notifications", SearchNotificationsRequest.class, Notification.class)
                .query((session, params) -> params.toQuery(session));
    }

    /** Les catégories coupées ; toutes les autres sont actives. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> notificationPreferences() {
        return QueryDeclaration.one("notification-preferences", QueryDeclaration.NoParams.class, NotificationPreferences.class)
                .query((session, _) -> new NotificationQuery.GetNotificationPreferencesQuery(new PlayerIdentifier(session.userId().value())));
    }
}
