package com.joutio.bff.screen.notifications;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Les Notifications, relues à l'ouverture, à chaque page et au signal {@code NOTIFICATIONS}. */
@RestController
public class NotificationsScreenController {

    private final NotificationsService notifications;

    public NotificationsScreenController(NotificationsService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/api/screens/notifications")
    public CompletableFuture<NotificationsScreen> notifications(@Valid NotificationsScreenRequest request,
                                                                SessionPlayer player) {
        return notifications.screen(player.userId(), request);
    }
}
