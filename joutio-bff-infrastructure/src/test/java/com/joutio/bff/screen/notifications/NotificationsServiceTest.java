package com.joutio.bff.screen.notifications;

import com.joutio.bff.screen.shared.NotificationItem;
import com.joutio.bff.screen.shared.NotificationItems;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.NotificationSourceIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationType;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les Notifications : le nombre de non-lues et la page demandée, la plus récente d'abord, assemblée. */
class NotificationsServiceTest {

    private static final PlayerIdentifier RECIPIENT = new PlayerIdentifier("me");

    private final NotificationReads notifications = mock(NotificationReads.class);
    private final NotificationItems items = mock(NotificationItems.class);
    private final NotificationsService service = new NotificationsService(notifications, items);

    @Test
    void the_requested_page_is_read_newest_first_and_assembled() {
        Notification follow = new Notification(new NotificationIdentifier("n1"), RECIPIENT, NotificationType.FOLLOW,
                new PlayerIdentifier("ada"), new NotificationSourceIdentifier("ada"), null, null, null, null, null,
                NOW, 0);
        NotificationItem item = new NotificationItem("n1", NotificationType.FOLLOW, null, null, "ada", null, null,
                null, false, NOW);
        when(notifications.inbox(ME)).thenReturn(completedFuture(new NotificationInbox(RECIPIENT, 4, 7)));
        when(notifications.notifications(eq(ME), any())).thenReturn(completedFuture(page(31, List.of(follow))));
        when(items.of(ME, List.of(follow))).thenReturn(completedFuture(List.of(item)));

        NotificationsScreen screen = service.screen(ME, new NotificationsScreenRequest(1, 20)).join();

        assertThat(screen.unread()).isEqualTo(4);
        assertThat(screen.notifications().content()).containsExactly(item);
        assertThat(screen.notifications().totalElements()).isEqualTo(31);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(notifications).notifications(eq(ME), request.capture());
        assertThat(request.getValue().sorts().getFirst().property()).isEqualTo("createdAt");
        assertThat(request.getValue().page().number()).isEqualTo(1);
        assertThat(request.getValue().page().size()).isEqualTo(20);
    }
}
