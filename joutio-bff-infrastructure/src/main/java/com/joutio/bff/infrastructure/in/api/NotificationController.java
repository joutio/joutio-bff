package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.PlayerReads;
import com.joutio.bff.infrastructure.in.api.request.PageParams;
import com.joutio.microservice.security.SecurityHelper;
import com.joutio.notification.domain.model.NotificationPageResponse;
import com.joutio.notification.domain.model.NotificationPreference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Inbox du joueur connecté, en lectures REST relues à l'ouverture : la page ({@code /api/notifications}) et les
 * préférences ({@code /api/notification-preferences}). Le compteur de non-lues et les commandes sont au catalogue.
 */
@RestController
public class NotificationController {

    private static final int MAX_PAGE_SIZE = 100;

    private final PlayerReads reads;

    public NotificationController(PlayerReads reads) {
        this.reads = reads;
    }

    @GetMapping("/api/notifications")
    public CompletableFuture<ResponseEntity<NotificationPageResponse>> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return reads.notifications(SecurityHelper.getUserId(), unreadOnly, page, size).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/api/notification-preferences")
    public CompletableFuture<ResponseEntity<List<NotificationPreference>>> preferences() {
        return reads.notificationPreferences(SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }
}
