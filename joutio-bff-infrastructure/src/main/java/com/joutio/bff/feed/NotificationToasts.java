package com.joutio.bff.feed;

import com.joutio.bff.screen.shared.NotificationItem;
import com.joutio.bff.screen.shared.NotificationItems;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Les toasts, comme sur les plateformes de jeu (la notification temps réel porte son contenu, la boîte se relit à
 * part) : la file personnelle {@code /user/queue/notifications} ({@link PersonalQueue}) pousse chaque notification
 * créée pour le joueur ({@code WatchNotificationsQuery}), assemblée en {@link NotificationItem} (acteur, sujet). Elle
 * ne rejoue rien : une notification manquée hors connexion se retrouve dans la boîte, que le signal
 * {@code NOTIFICATIONS} du fil fait relire.
 */
@Component
public class NotificationToasts {

    public static final String DESTINATION = "/user/queue/notifications";

    private static final Logger logger = LoggerFactory.getLogger(NotificationToasts.class);
    private static final Duration LINGER = Duration.ofSeconds(5);

    private final NotificationReads notifications;
    private final NotificationItems items;
    private final PersonalQueue toasts;

    @Autowired
    public NotificationToasts(NotificationReads notifications, NotificationItems items,
                              SimpMessageSendingOperations messaging) {
        this(notifications, items, messaging, LINGER);
    }

    NotificationToasts(NotificationReads notifications, NotificationItems items,
                       SimpMessageSendingOperations messaging, Duration linger) {
        this.notifications = notifications;
        this.items = items;
        this.toasts = new PersonalQueue("notifications", this::toasts, messaging, linger);
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        toasts.subscribed(event);
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        toasts.unsubscribed(event);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        toasts.disconnected(event);
    }

    @PreDestroy
    public void shutdown() {
        toasts.close();
    }

    int openToasts() {
        return toasts.openStreams();
    }

    /**
     * Chaque notification créée pour le joueur, assemblée, dans l'ordre de création. Une notification qui ne s'assemble
     * pas (lecture en échec) n'a pas de toast : elle reste dans la boîte.
     */
    private Flux<NotificationItem> toasts(UserIdentifier playerId) {
        return Reopening.of("notification-toasts", notifications.watchCreated(playerId))
                .concatMap(created -> Mono.fromFuture(() -> items.created(playerId, created))
                        .onErrorResume(failure -> {
                            logger.warn("Toast of notification {} not assembled: {}",
                                    created.notificationId(), failure.toString());
                            return Mono.empty();
                        }));
    }
}
