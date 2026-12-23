package com.joutio.bff.feed;

import com.joutio.bff.shared.infrastructure.in.websocket.SessionSubscriptions;
import com.joutio.bff.shared.infrastructure.in.websocket.SharedStreams;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Function;

/**
 * Une file personnelle {@code /user/queue/<nom>}, par pod et par joueur : le broker est simple et local à chaque pod,
 * donc chaque pod ouvre la source du joueur dès qu'une de ses sessions sur ce pod s'abonne à la file, et en envoie
 * chaque valeur à ses sessions. Les abonnements sont comptés par références ({@link SharedStreams}) ; la source se
 * ferme après le dernier départ (désabonnement, {@code DISCONNECT}, fermeture abrupte du socket), passé {@code linger}.
 *
 * <p>Les événements de session de Spring suffisent : la file ne rejoue aucune valeur au nouvel abonné. Une session
 * terminée garde une marque ({@link SessionSubscriptions}) pour qu'un {@code SUBSCRIBE} traité après la fermeture du
 * socket n'ouvre rien. Le broker n'accepte sur {@code /user/...} que les abonnements de la session elle-même.</p>
 */
final class PersonalQueue {

    private static final Duration ENDED_RETENTION = Duration.ofMinutes(1);

    private final String destination;
    private final String userDestination;
    private final Function<UserIdentifier, Flux<?>> source;
    private final SimpMessageSendingOperations messaging;
    private final ScheduledExecutorService scheduler;
    private final SessionSubscriptions<UserIdentifier> sessions;
    /** Sources ouvertes sur ce pod, par joueur. */
    private final SharedStreams<UserIdentifier> streams;

    /**
     * @param name   le nom de la file : {@code feed} sert {@code /user/queue/feed}
     * @param source ce que la file envoie au joueur
     */
    PersonalQueue(String name, Function<UserIdentifier, Flux<?>> source, SimpMessageSendingOperations messaging,
                  Duration linger) {
        this.userDestination = "/queue/" + name;
        this.destination = "/user" + userDestination;
        this.source = source;
        this.messaging = messaging;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "personal-queue-" + name);
            thread.setDaemon(true);
            return thread;
        });
        this.sessions = new SessionSubscriptions<>(scheduler, ENDED_RETENTION);
        this.streams = new SharedStreams<>(this::open, linger, scheduler);
    }

    String destination() {
        return destination;
    }

    void subscribed(SessionSubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        Principal user = event.getUser();
        if (user == null || sessionId == null || subscriptionId == null
                || !destination.equals(SimpMessageHeaderAccessor.getDestination(headers))) {
            return;
        }
        UserIdentifier playerId = new UserIdentifier(user.getName());
        if (sessions.subscribe(sessionId, subscriptionId, playerId, streams::release)) {
            streams.acquire(playerId);
        }
    }

    void unsubscribed(SessionUnsubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        if (sessionId != null && subscriptionId != null) {
            sessions.unsubscribe(sessionId, subscriptionId, streams::release);
        }
    }

    /** Trame {@code DISCONNECT} ou socket fermé : libère les sources de la session. */
    void disconnected(SessionDisconnectEvent event) {
        if (event.getSessionId() != null) {
            sessions.end(event.getSessionId(), streams::release);
        }
    }

    void close() {
        scheduler.shutdownNow();
        streams.closeAll();
        sessions.clear();
    }

    int openStreams() {
        return streams.open();
    }

    private Disposable open(UserIdentifier playerId) {
        return source.apply(playerId).subscribe(value ->
                messaging.convertAndSendToUser(playerId.value(), userDestination, value));
    }
}
