package com.joutio.bff.infrastructure.out.messaging;

import com.joutio.bff.infrastructure.in.api.response.AchievementView;
import com.joutio.progression.domain.event.BadgeProgressEvent;
import com.joutio.progression.domain.event.TopicProgressEvent;
import com.joutio.progression.domain.model.Badge;
import com.joutio.progression.domain.model.BadgeProgress;
import com.joutio.progression.domain.model.TopicProgress;
import com.joutio.progression.domain.model.MasteryTier;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Fan-out éphémère des déblocages : chaque événement du profile part sur le topic du joueur
 * concerné, avec le détail nécessaire à la célébration côté client.
 */
class AchievementPublisherTest {

    private static final String USER_ID = "user-1";
    private static final Instant AT = Instant.parse("2026-10-15T18:00:00Z");
    private static final String DESTINATION = "/topic/achievements/" + USER_ID;

    private final SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
    private final AchievementPublisher publisher = new AchievementPublisher(messagingTemplate);

    @Test
    void badgeEarned_publishesBadgeAchievement() {
        publisher.onBadgeEarned(new BadgeProgressEvent.BadgeEarnedEvent(
                USER_ID, Badge.DUELIST_DIAMANT, AT, "game-1", BadgeProgress.initial(USER_ID)));

        verify(messagingTemplate).convertAndSend(eq(DESTINATION), eq(AchievementView.badge(
                "DUELIST_DIAMANT", "Mythe vivant", "VOLUME", "DIAMANT",
                Badge.DUELIST_DIAMANT.metric().name(), Badge.DUELIST_DIAMANT.target(), "game-1", AT)));
    }

    @Test
    void masteryTierReached_publishesTitleAchievement() {
        publisher.onMasteryTierReached(new TopicProgressEvent.MasteryTierReachedEvent(
                USER_ID, "topic-1", MasteryTier.OR, AT, TopicProgress.initial(USER_ID, "topic-1")));

        verify(messagingTemplate).convertAndSend(eq(DESTINATION),
                eq(AchievementView.title("topic-1", "OR", AT)));
    }

    @Test
    void publishesNothingWithoutUserId() {
        publisher.onBadgeEarned(new BadgeProgressEvent.BadgeEarnedEvent(
                null, Badge.FIRST_WIN, AT, "game-1", BadgeProgress.initial("u0")));

        verifyNoInteractions(messagingTemplate);
    }
}
