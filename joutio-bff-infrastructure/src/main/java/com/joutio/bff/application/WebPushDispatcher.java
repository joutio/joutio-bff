package com.joutio.bff.application;

import com.joutio.notification.domain.event.NotificationEvent;
import com.joutio.notification.domain.model.ActorSnapshot;
import com.joutio.notification.domain.model.NotificationType;
import org.jspecify.annotations.Nullable;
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
            List<PushSubscription> subscriptions = subscriptionService.subscriptionsOf(event.recipientId().value());
            if (subscriptions.isEmpty()) {
                return;
            }
            WebPushMessage message = toMessage(event);
            for (PushSubscription subscription : subscriptions) {
                WebPushGateway.SendStatus status = pushGateway.send(subscription, message);
                if (status == WebPushGateway.SendStatus.GONE) {
                    subscriptionService.unregister(event.recipientId().value(), subscription.endpoint());
                }
            }
        } catch (RuntimeException e) {
            logger.warn("Web Push ignoré pour la notification {}: {}",
                    event.notificationId(), e.toString());
        }
    }

    private WebPushMessage toMessage(NotificationEvent.NotificationCreatedEvent event) {
        // Un signalement reste anonyme : ni identifiant ni pseudonyme du signalant.
        String actorId = null;
        String actorPseudonym = null;
        ActorSnapshot actor = event.actor();
        if (actor != null && event.type() != NotificationType.QUESTION_REPORTED) {
            actorId = actor.playerId().value();
            if (actor.pseudonym() != null) {
                actorPseudonym = actor.pseudonym().value();
            }
        }
        String topicId = null;
        if (event.topicId() != null) {
            topicId = event.topicId().value();
        }
        String gameId = null;
        if (event.gameId() != null) {
            gameId = event.gameId().value();
        }
        String sourceId = event.sourceId().value();
        return new WebPushMessage(
                event.notificationId().value(),
                event.type().name(),
                actorId,
                actorPseudonym,
                sourceId,
                topicId,
                gameId,
                event.expiresAt(),
                pathFor(event.type(), sourceId, topicId, gameId, actorId));
    }

    /** Route applicative canonique du clic : chaque client la mappe (web : URL, mobile : deep link). */
    private static String pathFor(NotificationType type,
                                  String sourceId,
                                  @Nullable String topicId,
                                  @Nullable String gameId,
                                  @Nullable String actorId) {
        return switch (type) {
            // Invitation : carte du défi dans l'espace Social (onglet Défis & Salons, reçus).
            case CHALLENGE_RECEIVED -> "/social?tab=challenges&type=received&room=" + sourceId;
            // Partie créée (gameId attaché) : arène ; sinon salle encore ouverte.
            case ROOM_ACCEPTED -> {
                if (gameId != null) {
                    yield "/game/" + gameId;
                }
                yield "/rooms/" + sourceId;
            }
            // Relance (« wizz ») : la salle d'attente (sourceId = roomId).
            case WIZZ -> "/rooms/" + sourceId;
            case FOLLOW -> {
                if (actorId != null) {
                    yield "/players/" + actorId;
                }
                yield "/notifications";
            }
            case QUESTION_REPORTED, TOPIC_UNPUBLISHED -> {
                if (topicId != null) {
                    yield "/topics/" + topicId;
                }
                yield "/notifications";
            }
            default -> "/notifications";
        };
    }

}
