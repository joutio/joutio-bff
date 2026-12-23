package com.joutio.bff.action.notification;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.command.NotificationCommand.DeleteAllNotificationsCommand;
import com.joutio.notification.domain.command.NotificationCommand.DeleteNotificationCommand;
import com.joutio.notification.domain.command.NotificationCommand.MarkAllNotificationsReadCommand;
import com.joutio.notification.domain.command.NotificationCommand.MarkNotificationReadCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.DisableNotificationCategoryCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.EnableNotificationCategoryCommand;
import com.joutio.notification.domain.command.PushDeviceCommand.UnregisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me/notifications}, {@code /api/me/notification-categories}, {@code /api/me/push-devices} — la boîte, les
 * préférences et les appareils push du joueur connecté. Notification juge tout : seul le destinataire agit sur une
 * notification, {@code ACCOUNT} ne se coupe pas, une installation n'appartient qu'à un joueur.
 */
@RestController
public class NotificationController {

    private final CommandGateway commands;

    public NotificationController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/api/me/notifications/{notificationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> read(@PathVariable String notificationId, SessionPlayer player) {
        return send(new MarkNotificationReadCommand(new NotificationIdentifier(notificationId), playerOf(player)));
    }

    /** Toutes les non-lues : une commande par notification, chez notification. */
    @PutMapping("/api/me/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> readAll(SessionPlayer player) {
        return send(new MarkAllNotificationsReadCommand(playerOf(player)));
    }

    @DeleteMapping("/api/me/notifications/{notificationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> delete(@PathVariable String notificationId, SessionPlayer player) {
        return send(new DeleteNotificationCommand(new NotificationIdentifier(notificationId), playerOf(player)));
    }

    /** Toute la boîte : une commande par notification, chez notification. */
    @DeleteMapping("/api/me/notifications")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> deleteAll(SessionPlayer player) {
        return send(new DeleteAllNotificationsCommand(playerOf(player)));
    }

    /** Réactive une catégorie ; un fait seulement si l'état change. */
    @PutMapping("/api/me/notification-categories/{category}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> enable(@PathVariable NotificationCategory category, SessionPlayer player) {
        return send(EnableNotificationCategoryCommand.of(playerOf(player), category));
    }

    /** Coupe une catégorie ; {@code ACCOUNT} est refusé par notification. */
    @DeleteMapping("/api/me/notification-categories/{category}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> disable(@PathVariable NotificationCategory category, SessionPlayer player) {
        return send(DisableNotificationCategoryCommand.of(playerOf(player), category));
    }

    /** Inscrit l'installation, ou change son jeton ; notification la retire à son titulaire précédent. */
    @PutMapping("/api/me/push-devices/{installationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> register(@Valid PushInstallation installation,
                                            @Valid @RequestBody RegisterPushDeviceRequest request,
                                            SessionPlayer player) {
        return send(request.toCommand(playerOf(player), installation.toIdentifier()));
    }

    /** Sans effet si l'installation n'est pas celle du joueur. */
    @DeleteMapping("/api/me/push-devices/{installationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unregister(@Valid PushInstallation installation, SessionPlayer player) {
        return send(UnregisterPushDeviceCommand.of(playerOf(player), installation.toIdentifier()));
    }

    private CompletableFuture<Void> send(Object command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
