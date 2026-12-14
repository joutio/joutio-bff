package com.joutio.bff.infrastructure.in.websocket;

import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationType;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.annotation.PreDestroy;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Toasts de notification : pont de {@code /topic/notifications/{userId}} sur la requête vivante
 * {@link NotificationQuery.WatchNotificationsQuery} du service notification, sans groupe Kafka instance-scopé.
 *
 * <p>Un seul abonnement par destinataire et par pod, compté par références sur les abonnements des sessions ; fermé
 * après un court délai au dernier départ (ou déconnexion de socket), rouvert après la perte des fournisseurs. Le
 * destinataire seul peut s'abonner (contrôle fait avant le broker par {@link QueryChannelConfiguration}). Le fait
 * poussé est la création brute, sans enveloppe ; l'acteur d'un signalement n'y figure jamais.</p>
 */
@Component
public class NotificationToasts {

    public static final String DESTINATION_PREFIX = "/topic/notifications/";

    private static final Logger logger = LoggerFactory.getLogger(NotificationToasts.class);
    private static final Duration FIRST_REOPEN = Duration.ofSeconds(1);
    private static final Duration MAX_REOPEN = Duration.ofSeconds(30);
    private static final Duration LINGER = Duration.ofSeconds(5);

    private final QueryGateway queryGateway;
    private final QuerySender sender;
    private final Duration linger;
    private final ScheduledExecutorService scheduler;
    /** Abonnements par session : sessionId → subscriptionId → destination. */
    private final Map<String, Map<String, String>> sessions = new ConcurrentHashMap<>();
    /** Relais ouverts par destination. */
    private final Map<String, Toast> toasts = new ConcurrentHashMap<>();

    @Autowired
    public NotificationToasts(QueryGateway queryGateway, QuerySender sender) {
        this(queryGateway, sender, LINGER);
    }

    NotificationToasts(QueryGateway queryGateway, QuerySender sender, Duration linger) {
        this.queryGateway = queryGateway;
        this.sender = sender;
        this.linger = linger;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "notification-toasts");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Le destinataire d'une destination {@code /topic/notifications/{userId}} ; vide pour une autre destination. */
    public static Optional<String> recipientOf(String destination) {
        if (!destination.startsWith(DESTINATION_PREFIX)) {
            return Optional.empty();
        }
        String recipient = destination.substring(DESTINATION_PREFIX.length());
        if (recipient.isEmpty() || recipient.indexOf('/') >= 0) {
            return Optional.empty();
        }
        return Optional.of(recipient);
    }

    /** Abonnement inscrit par le broker. Une destination de toast ouvre ou reprend son relais. */
    public void subscribed(String sessionId, String subscriptionId, String destination) {
        recipientOf(destination).ifPresent(recipient -> {
            String previous = sessions.computeIfAbsent(sessionId, _ -> new ConcurrentHashMap<>())
                    .put(subscriptionId, destination);
            if (previous != null) {
                release(previous);
            }
            acquire(destination, recipient);
        });
    }

    public void unsubscribed(String sessionId, String subscriptionId) {
        Map<String, String> session = sessions.get(sessionId);
        String destination = session == null ? null : session.remove(subscriptionId);
        if (destination != null) {
            release(destination);
        }
    }

    public void disconnected(String sessionId) {
        Map<String, String> session = sessions.remove(sessionId);
        if (session != null) {
            session.values().forEach(this::release);
        }
    }

    /** Fermeture de socket sans trame {@code DISCONNECT} : libère les relais de la session. */
    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        if (event.getSessionId() != null) {
            disconnected(event.getSessionId());
        }
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        toasts.values().forEach(Toast::close);
        toasts.clear();
        sessions.clear();
    }

    int openToasts() {
        return toasts.size();
    }

    private void acquire(String destination, String recipient) {
        boolean[] created = {false};
        Toast toast = toasts.compute(destination, (key, existing) -> {
            Toast current = existing;
            if (current == null) {
                current = new Toast(destination, recipient);
                created[0] = true;
            }
            current.subscribers++;
            current.keep();
            return current;
        });
        if (created[0]) {
            toast.open();
        }
    }

    private void release(String destination) {
        Toast[] closing = {null};
        toasts.computeIfPresent(destination, (key, toast) -> {
            if (--toast.subscribers > 0) {
                return toast;
            }
            if (linger.isZero()) {
                closing[0] = toast;
                return null;
            }
            toast.expireLater();
            return toast;
        });
        if (closing[0] != null) {
            closing[0].close();
        }
    }

    private void expire(String destination, Toast expiring) {
        Toast[] closing = {null};
        toasts.computeIfPresent(destination, (key, toast) -> {
            if (toast != expiring || toast.subscribers > 0) {
                return toast;
            }
            closing[0] = toast;
            return null;
        });
        if (closing[0] != null) {
            closing[0].close();
        }
    }

    /** Fait public poussé au client : la création brute, acteur retiré pour un signalement. */
    private static NotificationCreatedEvent publicEvent(NotificationCreatedEvent event) {
        if (event.type() != NotificationType.QUESTION_REPORTED) {
            return event;
        }
        return new NotificationCreatedEvent(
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

    /** L'abonnement du pod à un destinataire ; compteurs et fermeture gardés par {@code toasts.compute}. */
    private final class Toast {

        private final String destination;
        private final String recipient;
        private int subscribers;
        private ScheduledFuture<?> expiry;
        private SubscriptionQueryResult<NotificationCreatedEvent, NotificationCreatedEvent> result;
        private int generation;
        private boolean closed;
        private Duration backoff = FIRST_REOPEN;

        Toast(String destination, String recipient) {
            this.destination = destination;
            this.recipient = recipient;
        }

        void keep() {
            if (expiry != null) {
                expiry.cancel(false);
                expiry = null;
            }
        }

        void expireLater() {
            try {
                expiry = scheduler.schedule(() -> expire(destination, this), linger.toMillis(), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException stopped) {
                // Pod en arrêt : tout est fermé par shutdown().
            }
        }

        synchronized void open() {
            if (closed) {
                return;
            }
            int current = ++generation;
            try {
                result = queryGateway.subscriptionQuery(
                        new NotificationQuery.WatchNotificationsQuery(new PlayerIdentifier(recipient)),
                        ResponseTypes.instanceOf(NotificationCreatedEvent.class),
                        ResponseTypes.instanceOf(NotificationCreatedEvent.class));
            } catch (RuntimeException failure) {
                failed(current, failure);
                return;
            }
            result.initialResult().subscribe(ignored -> { }, failure -> failed(current, failure));
            result.updates().subscribe(event -> received(current, event), failure -> failed(current, failure), () -> { });
        }

        synchronized void close() {
            closed = true;
            generation++;
            cancel();
        }

        private synchronized void received(int current, NotificationCreatedEvent event) {
            if (current == generation && event != null) {
                sender.broadcast(destination, publicEvent(event));
            }
        }

        private synchronized void failed(int current, Throwable failure) {
            if (current != generation || closed) {
                return;
            }
            generation++;
            cancel();
            Duration delay = backoff;
            backoff = backoff.multipliedBy(2).compareTo(MAX_REOPEN) > 0 ? MAX_REOPEN : backoff.multipliedBy(2);
            logger.warn("Notification watch {} lost its providers, reopening in {} ms: {}", destination,
                    delay.toMillis(), failure.toString());
            try {
                scheduler.schedule(this::open, delay.toMillis(), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException stopped) {
                // Pod en arrêt : les clients se réabonneront ailleurs.
            }
        }

        private void cancel() {
            if (result != null) {
                result.cancel();
                result = null;
            }
        }
    }
}
