package com.joutio.bff.catalog.infrastructure.in.websocket;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Abonnements des sessions STOMP à un relais : sessionId → subscriptionId → destination.
 *
 * <p>Une session terminée garde une marque pendant {@code endedRetention} : la fermeture d'un socket
 * ({@code SessionDisconnectEvent}) part du thread du socket et peut précéder une trame {@code SUBSCRIBE} encore en
 * file dans le canal entrant. Sans la marque, cette trame rouvrirait la session et son relais ne serait plus jamais
 * libéré (relais résiduels après la fin d'une campagne de charge).</p>
 */
@PrimaryAdapter
final class SessionSubscriptions {

    private static final Map<String, String> ENDED = Map.of();

    private final ScheduledExecutorService scheduler;
    private final Duration endedRetention;
    private final Map<String, Map<String, String>> sessions = new ConcurrentHashMap<>();

    SessionSubscriptions(ScheduledExecutorService scheduler, Duration endedRetention) {
        this.scheduler = scheduler;
        this.endedRetention = endedRetention;
    }

    /**
     * Inscrit un abonnement.
     *
     * @return {@code false} si la session est déjà terminée : l'appelant n'ouvre rien
     */
    boolean subscribe(String sessionId, String subscriptionId, String destination, Releaser releaser) {
        boolean[] accepted = {false};
        String[] replaced = {null};
        sessions.compute(sessionId, (id, subscriptions) -> {
            if (subscriptions == ENDED) {
                return ENDED;
            }
            Map<String, String> current = subscriptions;
            if (current == null) {
                current = new HashMap<>();
            }
            replaced[0] = current.put(subscriptionId, destination);
            accepted[0] = true;
            return current;
        });
        if (replaced[0] != null) {
            releaser.release(replaced[0]);
        }
        return accepted[0];
    }

    /** Retire un abonnement et libère sa destination. */
    void unsubscribe(String sessionId, String subscriptionId, Releaser releaser) {
        String[] removed = {null};
        sessions.computeIfPresent(sessionId, (id, subscriptions) -> {
            if (subscriptions != ENDED) {
                removed[0] = subscriptions.remove(subscriptionId);
            }
            return subscriptions;
        });
        if (removed[0] != null) {
            releaser.release(removed[0]);
        }
    }

    /** Termine la session (trame {@code DISCONNECT} ou socket fermé) et libère toutes ses destinations. */
    void end(String sessionId, Releaser releaser) {
        Map<String, String> ended = sessions.put(sessionId, ENDED);
        if (ended == ENDED) {
            return;
        }
        try {
            scheduler.schedule(() -> sessions.computeIfPresent(sessionId,
                            (id, subscriptions) -> subscriptions == ENDED ? null : subscriptions),
                    endedRetention.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : tout est effacé par clear().
        }
        Collection<String> destinations = ended == null ? List.of() : ended.values();
        destinations.forEach(releaser::release);
    }

    void clear() {
        sessions.clear();
    }

    /** Sessions suivies, marques des sessions terminées comprises. */
    int tracked() {
        return sessions.size();
    }

    @FunctionalInterface
    interface Releaser {
        void release(String destination);
    }
}
