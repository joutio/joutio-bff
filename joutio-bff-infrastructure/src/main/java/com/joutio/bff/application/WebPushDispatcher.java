package com.joutio.bff.application;

import com.joutio.notification.domain.event.NotificationEvent;
import com.joutio.notification.domain.model.NotificationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Envoie les notifications personnelles en Web Push, en complément du fan-out STOMP : le client
 * reçoit l'événement même applicatif fermé. Le statut {@code GONE} purge les abonnements révoqués.
 *
 * <p>Appelé hors du thread des tracking processors (executor dédié). Le pseudonyme de l'acteur est porté par
 * l'événement (copie locale de notification) : aucune lecture. L'échec d'un envoi n'est jamais propagé.</p>
 */
@Service
public class WebPushDispatcher {

    private static final Logger logger = LoggerFactory.getLogger(WebPushDispatcher.class);

    private final PushSubscriptionService subscriptionService;
    private final WebPushGateway pushGateway;

    public WebPushDispatcher(PushSubscriptionService subscriptionService, WebPushGateway pushGateway) {
        this.subscriptionService = subscriptionService;
        this.pushGateway = pushGateway;
    }

    public void dispatch(NotificationEvent.NotificationCreatedEvent event) {
        try {
            List<PushSubscription> subscriptions = subscriptionService.subscriptionsOf(event.userId());
            if (subscriptions.isEmpty()) {
                return;
            }
            WebPushMessage message = toMessage(event);
            for (PushSubscription subscription : subscriptions) {
                WebPushGateway.SendStatus status = pushGateway.send(subscription, message);
                if (status == WebPushGateway.SendStatus.GONE) {
                    subscriptionService.unregister(event.userId(), subscription.endpoint());
                }
            }
        } catch (RuntimeException e) {
            logger.warn("Web Push ignoré pour la notification {}: {}",
                    event.notificationId(), e.toString());
        }
    }

    private WebPushMessage toMessage(NotificationEvent.NotificationCreatedEvent event) {
        // Un signalement reste anonyme : ni identifiant ni pseudonyme du signalant (anciennes notifications comprises).
        boolean anonymous = event.type() == NotificationType.QUESTION_REPORTED;
        return new WebPushMessage(
                event.notificationId(),
                event.type().name(),
                anonymous ? null : event.actorId(),
                anonymous ? null : event.actorPseudonym(),
                event.sourceId(),
                event.topicId(),
                event.gameId(),
                event.expiresAt(),
                pathFor(event));
    }

    /** Route applicative canonique du clic : chaque client la mappe (web : URL, mobile : deep link). */
    private static String pathFor(NotificationEvent.NotificationCreatedEvent event) {
        return switch (event.type()) {
            // Invitation : carte du défi dans l'espace Social (onglet Défis & Salons, reçus).
            case CHALLENGE_RECEIVED -> event.sourceId() != null
                    ? "/social?tab=challenges&type=received&room=" + event.sourceId()
                    : "/notifications";
            // Partie créée (gameId attaché) : arène ; sinon salle encore ouverte.
            case ROOM_ACCEPTED -> event.gameId() != null
                    ? "/game/" + event.gameId()
                    : (event.sourceId() != null ? "/rooms/" + event.sourceId() : "/notifications");
            // Relance (« wizz ») : la salle d'attente (sourceId = roomId).
            case WIZZ -> event.sourceId() != null
                    ? "/rooms/" + event.sourceId()
                    : "/notifications";
            case FOLLOW -> event.actorId() != null ? "/players/" + event.actorId() : "/notifications";
            case QUESTION_REPORTED, TOPIC_DRAFTED -> event.topicId() != null
                    ? "/topics/" + event.topicId()
                    : "/notifications";
            default -> "/notifications";
        };
    }

}
