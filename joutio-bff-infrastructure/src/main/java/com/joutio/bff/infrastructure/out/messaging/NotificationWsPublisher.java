package com.joutio.bff.infrastructure.out.messaging;

import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.model.NotificationResponse;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Pousse chaque notification créée sur {@code /topic/notifications/{userId}} ({@link NotificationResponse}) : l'app
 * en fait un toast. L'inbox se relit à l'ouverture et son badge suit la ressource {@code unread-notifications}.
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
        messagingTemplate.convertAndSend(DESTINATION_PREFIX + event.userId(), new NotificationResponse(
                event.notificationId(), event.type(), NotificationResponse.visibleActor(event.type(), event.actorId()),
                event.sourceId(), event.topicId(), event.gameId(), event.expiresAt(), null, event.createdAt()));
    }
}
