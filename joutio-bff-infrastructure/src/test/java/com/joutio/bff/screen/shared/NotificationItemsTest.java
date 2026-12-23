package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.NotificationSourceIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.identifier.TopicIdentifier;
import com.joutio.notification.domain.model.ActorSnapshot;
import com.joutio.notification.domain.model.NotificationType;
import com.joutio.notification.domain.query.Notification;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les notifications assemblées : acteurs et sujets lus en un lot chacun, absents sans profil ni carte. */
class NotificationItemsTest {

    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final NotificationItems items = new NotificationItems(players, topics);

    @BeforeEach
    void setUp() {
        when(players.profiles(anyCollection())).thenReturn(completedFuture(List.of(profile("ada", "Ada", false))));
        when(topics.cardsByIds(anyCollection()))
                .thenReturn(completedFuture(List.of(card("t1", TopicCategory.HISTORY, "Rome", null))));
        when(players.settings(ME)).thenReturn(completedFuture(
                PlayerSettings.defaults(new com.joutio.player.domain.identifier.PlayerIdentifier("me"))));
    }

    @Test
    void the_inbox_shows_each_actor_and_topic_read_once_in_the_order_of_the_notifications() {
        List<NotificationItem> shown = items.of(ME, List.of(
                notification("n1", "ada", "t1", true),
                notification("n2", "ada", null, false),
                notification("n3", "ghost", "t9", false))).join();

        assertThat(shown).extracting(NotificationItem::notificationId).containsExactly("n1", "n2", "n3");
        assertThat(shown.get(0).actor().pseudonym()).isEqualTo("Ada");
        assertThat(shown.get(0).topic().topicId()).isEqualTo("t1");
        assertThat(shown.get(0).read()).isTrue();
        assertThat(shown.get(1).topic()).isNull();
        assertThat(shown.get(2).actor()).isNull();
        assertThat(shown.get(2).topic()).isNull();
        verify(players).profiles(List.of("ada", "ghost"));
        verify(topics).cardsByIds(List.of("t1", "t9"));
    }

    @Test
    void a_created_notification_is_shown_unread_with_its_actor_and_topic() {
        NotificationCreatedEvent created = new NotificationCreatedEvent(new NotificationIdentifier("n1"),
                new PlayerIdentifier("me"), NotificationType.CHALLENGE_RECEIVED,
                new ActorSnapshot(new PlayerIdentifier("ada"), null), new NotificationSourceIdentifier("c1"),
                new TopicIdentifier("t1"), null, null, NOW, NOW);

        NotificationItem shown = items.created(ME, created).join();

        assertThat(shown.read()).isFalse();
        assertThat(shown.actor().pseudonym()).isEqualTo("Ada");
        assertThat(shown.topic().topicId()).isEqualTo("t1");
        assertThat(shown.expiresAt()).isEqualTo(NOW);
    }

    private static Notification notification(String id, String actorId, @Nullable String topicId, boolean read) {
        return new Notification(new NotificationIdentifier(id), new PlayerIdentifier("me"), NotificationType.FOLLOW,
                new PlayerIdentifier(actorId), new NotificationSourceIdentifier(actorId),
                topicId == null ? null : new TopicIdentifier(topicId), null, null, null, read ? NOW : null, NOW, 0);
    }
}
