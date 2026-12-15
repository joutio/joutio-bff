package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Searches;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.application.query.Read;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.notification.domain.command.NotificationCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.DisableNotificationCategoryCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.EnableNotificationCategoryCommand;
import com.joutio.notification.domain.command.PushDeviceCommand.RegisterPushDeviceCommand;
import com.joutio.notification.domain.command.PushDeviceCommand.UnregisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.InstallationIdentifier;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.model.PushPlatform;
import com.joutio.notification.domain.model.PushToken;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Inbox (notification) : la boîte ({@code notification-inbox}, non-lues) et chaque notification ({@code notification},
 * clé {@code joueur:notificationId}) en ressources, et les commandes de l'inbox. La page elle-même est une lecture
 * ponctuelle relue à l'ouverture ({@code notifications}), chaque ligne suivie ensuite par sa requête. Le destinataire
 * seul agit sur une notification : l'agrégat le vérifie. Les appareils inscrits au push Expo sont portés par les
 * préférences du joueur.
 */
@Configuration(proxyBeanMethods = false)
public class NotificationCatalog {

    /** Corps des commandes d'une notification. */
    public record NotificationCommandRequest(@NotBlank String notificationId) {
    }

    /** Corps de {@code enable-notification-category} et {@code disable-notification-category}. */
    public record NotificationCategoryRequest(@NotNull NotificationCategory category) {
    }

    /** Corps de {@code register-push-device} : l'installation de l'app mobile et son jeton Expo. */
    public record PushDeviceRequest(@NotBlank @Pattern(regexp = "[a-zA-Z0-9-]{16,64}") String installationId,
                                    @NotBlank @Size(max = PushToken.MAX_LENGTH) String token,
                                    @NotNull PushPlatform platform) {
    }

    /** Corps de {@code unregister-push-device}. */
    public record PushInstallationRequest(@NotBlank String installationId) {
    }

    @Bean
    Query<NotificationInbox> notificationInbox() {
        return Query.of("notification-inbox",
                        key -> new NotificationQuery.GetNotificationInboxQuery(new PlayerIdentifier(key)),
                        NotificationInbox.class)
                .access(Access.SELF);
    }

    @Bean
    Query<Notification> notification() {
        return Query.of("notification",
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

    /** Une installation n'appartient qu'à un joueur : notification la retire à son titulaire précédent. */
    @Bean
    Command<PushDeviceRequest> registerPushDevice() {
        return Command.of("register-push-device", PushDeviceRequest.class,
                (user, body) -> RegisterPushDeviceCommand.of(
                        new PlayerIdentifier(user),
                        new InstallationIdentifier(body.installationId()),
                        new PushToken(body.token()),
                        body.platform(),
                        Instant.now()));
    }

    /** Sans effet si l'installation n'est pas celle du joueur. */
    @Bean
    Command<PushInstallationRequest> unregisterPushDevice() {
        return Command.of("unregister-push-device", PushInstallationRequest.class,
                (user, body) -> UnregisterPushDeviceCommand.of(
                        new PlayerIdentifier(user),
                        new InstallationIdentifier(body.installationId()),
                        Instant.now()));
    }

    public record NotificationsParams(@Nullable Boolean unread,
                                      @Nullable @Min(0) Integer page,
                                      @Nullable @Min(1) @Max(100) Integer size) {

        public NotificationsParams {
            unread = Objects.requireNonNullElse(unread, false);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    /** Une page de la boîte, la plus récente d'abord ; la pastille est {@code notification-inbox}. */
    @Bean
    Read<NotificationsParams> notifications() {
        return Read.page("notifications", NotificationsParams.class, Notification.class)
                .query((user, params) -> {
                    List<FilterRequest> filters = new ArrayList<>();
                    if (params.unread()) {
                        filters.add(Searches.equalTo("unread", true));
                    }
                    return new NotificationQuery.SearchNotificationsQuery(
                            new PlayerIdentifier(user),
                            Searches.of(filters, Searches.descending("createdAt"), params.page(), params.size()));
                });
    }

    /** Les catégories coupées ; toutes les autres sont actives. */
    @Bean
    Read<Read.NoParams> notificationPreferences() {
        return Read.one("notification-preferences", Read.NoParams.class, NotificationPreferences.class)
                .query((user, _) -> new NotificationQuery.GetNotificationPreferencesQuery(new PlayerIdentifier(user)));
    }
}
