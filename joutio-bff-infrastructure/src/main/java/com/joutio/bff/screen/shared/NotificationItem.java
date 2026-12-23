package com.joutio.bff.screen.shared;

import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.GameIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.identifier.TopicIdentifier;
import com.joutio.notification.domain.model.NotificationType;
import com.joutio.notification.domain.model.TopicUnpublishReason;
import com.joutio.notification.domain.query.Notification;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * Une notification telle que la boîte et le toast la montrent.
 *
 * @param actor l'auteur de l'action, absent pour une notification sans acteur (signalement, compte) ou un joueur sans
 *              profil
 * @param topic le sujet concerné, absent sans sujet ou sans carte
 */
public record NotificationItem(String notificationId,
                               NotificationType type,
                               @Nullable PlayerCard actor,
                               @Nullable TopicItem topic,
                               String sourceId,
                               @Nullable String gameId,
                               @Nullable TopicUnpublishReason topicUnpublishReason,
                               @Nullable Instant expiresAt,
                               boolean read,
                               Instant createdAt) {

    /** La notification de la boîte, avec l'acteur et le sujet lus pour sa page. */
    public static NotificationItem of(Notification notification,
                                      Map<String, PlayerCard> actors,
                                      Map<String, TopicItem> topics) {
        return new NotificationItem(
                notification.notificationId().value(),
                notification.type(),
                shown(notification.actorId(), actors),
                shown(notification.topicId(), topics),
                notification.sourceId().value(),
                valueOf(notification.gameId()),
                notification.topicUnpublishReason(),
                notification.expiresAt(),
                notification.readAt() != null,
                notification.createdAt());
    }

    /** La notification tout juste créée, non lue, avec son acteur et son sujet. */
    public static NotificationItem created(NotificationCreatedEvent created,
                                           Map<String, PlayerCard> actors,
                                           Map<String, TopicItem> topics) {
        return new NotificationItem(
                created.notificationId().value(),
                created.type(),
                shown(actorOf(created), actors),
                shown(created.topicId(), topics),
                created.sourceId().value(),
                valueOf(created.gameId()),
                created.topicUnpublishReason(),
                created.expiresAt(),
                false,
                created.createdAt());
    }

    /** L'auteur d'une notification créée, absent d'une notification sans acteur. */
    public static @Nullable PlayerIdentifier actorOf(NotificationCreatedEvent created) {
        if (created.actor() == null) {
            return null;
        }
        return created.actor().playerId();
    }

    private static @Nullable PlayerCard shown(@Nullable PlayerIdentifier actorId, Map<String, PlayerCard> actors) {
        if (actorId == null) {
            return null;
        }
        return actors.get(actorId.value());
    }

    private static @Nullable TopicItem shown(@Nullable TopicIdentifier topicId, Map<String, TopicItem> topics) {
        if (topicId == null) {
            return null;
        }
        return topics.get(topicId.value());
    }

    private static @Nullable String valueOf(@Nullable GameIdentifier gameId) {
        if (gameId == null) {
            return null;
        }
        return gameId.value();
    }
}
