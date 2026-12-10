package com.joutio.bff.infrastructure.out.messaging;

import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.model.NotificationType;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Pousse chaque notification créée sur {@code /topic/notifications/{userId}} (le fait {@code NotificationCreatedEvent},
 * acteur masqué pour un signalement) : l'app en fait un toast. L'inbox se relit à l'ouverture et son badge suit la ressource
 * {@code notification-inbox}.
 *
 * <p>Groupe <b>instance-scopé</b> ({@code notification-ws}, suffixé par pod via le SDK) : chaque réplique ne connaît
 * que ses propres clients STOMP. Le push OS vit dans {@link NotificationPushPublisher}, groupe global.</p>
 */
@Service
@ProcessingGroup("notification-ws")
public class NotificationWsPublisher {

    private static final String DESTINATION_PREFIX = "/topic/notifications/";

    private final SimpMessagingTemplate messagingTemplate;

    public NotificationWsPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @EventHandler
    public void on(NotificationCreatedEvent event) {
        NotificationCreatedEvent shown = event;
        if (event.type() == NotificationType.QUESTION_REPORTED) {
            shown = new NotificationCreatedEvent(
                    event.notificationId(),
                    event.recipientId(),
                    event.type(),
                    null,
                    event.sourceId(),
                    event.topicId(),
                    event.gameId(),
                    event.topicUnpublishReason(),
                    event.expiresAt(),
                    event.createdAt());
        }
        messagingTemplate.convertAndSend(DESTINATION_PREFIX + event.recipientId().value(), shown);
    }
}
