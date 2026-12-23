package com.joutio.bff.screen.notifications;

import com.joutio.bff.screen.shared.NotificationItem;
import com.joutio.bff.screen.shared.NotificationItems;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lit les Notifications : en parallèle la boîte et la page demandée chez notification, puis les acteurs et les sujets
 * de la page.
 */
@Service
public class NotificationsService {

    private final NotificationReads notifications;
    private final NotificationItems items;

    public NotificationsService(NotificationReads notifications, NotificationItems items) {
        this.notifications = notifications;
        this.items = items;
    }

    public CompletableFuture<NotificationsScreen> screen(UserIdentifier playerId, NotificationsScreenRequest request) {
        CompletableFuture<NotificationInbox> inbox = notifications.inbox(playerId);
        CompletableFuture<SearchResponse<Notification>> page = notifications.notifications(playerId, searchOf(request));
        CompletableFuture<List<NotificationItem>> lines = page.thenCompose(found -> items.of(playerId, found.content()));
        return CompletableFuture.allOf(inbox, lines).thenApply(_ -> new NotificationsScreen(
                inbox.join().unread(),
                ScreenPages.withContent(page.join(), lines.join())));
    }

    /** La page demandée, la plus récente d'abord. */
    private static SearchRequest searchOf(NotificationsScreenRequest request) {
        return SearchRules.of(List.of(), SearchRules.descending("createdAt"),
                ScreenPages.of(request.page(), request.size()));
    }
}
