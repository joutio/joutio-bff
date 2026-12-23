package com.joutio.bff.shared.infrastructure.in.websocket;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Abonnements des sessions STOMP à un relais : sessionId → subscriptionId → clé du relais (le joueur du fil personnel,
 * le joueur et l'écran d'un canal de jeu).
 *
 * <p>Une session terminée garde une marque pendant {@code endedRetention} : la fermeture d'un socket
 * ({@code SessionDisconnectEvent}) part du thread du socket et peut précéder une trame {@code SUBSCRIBE} encore en
 * file dans le canal entrant. Sans la marque, cette trame rouvrirait la session et son relais ne serait plus jamais
 * libéré (relais résiduels après la fin d'une campagne de charge).</p>
 */
@PrimaryAdapter
public final class SessionSubscriptions<K> {


    private final ScheduledExecutorService scheduler;
    private final Duration endedRetention;
    /** Marque d'une session terminée, propre à cette instance. */
    private final Map<String, K> ended = Map.of();
    private final Map<String, Map<String, K>> sessions = new ConcurrentHashMap<>();

    public SessionSubscriptions(ScheduledExecutorService scheduler, Duration endedRetention) {
        this.scheduler = scheduler;
        this.endedRetention = endedRetention;
    }

    /**
     * Inscrit un abonnement.
     *
     * @return {@code false} si la session est déjà terminée : l'appelant n'ouvre rien
     */
    public boolean subscribe(String sessionId, String subscriptionId, K key, Releaser<K> releaser) {
        boolean[] accepted = {false};
        List<K> replaced = new ArrayList<>(1);
        sessions.compute(sessionId, (id, subscriptions) -> {
            if (subscriptions == ended) {
                return ended;
            }
            Map<String, K> current = subscriptions;
            if (current == null) {
                current = new HashMap<>();
            }
            K previous = current.put(subscriptionId, key);
            if (previous != null) {
                replaced.add(previous);
            }
            accepted[0] = true;
            return current;
        });
        replaced.forEach(releaser::release);
        return accepted[0];
    }

    /** Retire un abonnement et libère sa clé. */
    public void unsubscribe(String sessionId, String subscriptionId, Releaser<K> releaser) {
        List<K> removed = new ArrayList<>(1);
        sessions.computeIfPresent(sessionId, (id, subscriptions) -> {
            if (subscriptions != ended) {
                K key = subscriptions.remove(subscriptionId);
                if (key != null) {
                    removed.add(key);
                }
            }
            return subscriptions;
        });
        removed.forEach(releaser::release);
    }

    /** Termine la session (trame {@code DISCONNECT} ou socket fermé) et libère toutes ses clés. */
    public void end(String sessionId, Releaser<K> releaser) {
        Map<String, K> released = sessions.put(sessionId, ended);
        if (released == ended) {
            return;
        }
        try {
            scheduler.schedule(() -> sessions.computeIfPresent(sessionId,
                            (id, subscriptions) -> subscriptions == ended ? null : subscriptions),
                    endedRetention.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : tout est effacé par clear().
        }
        Collection<K> keys = released == null ? List.of() : released.values();
        keys.forEach(releaser::release);
    }

    public void clear() {
        sessions.clear();
    }

    /** Sessions suivies, marques des sessions terminées comprises. */
    public int tracked() {
        return sessions.size();
    }

    @FunctionalInterface
    public interface Releaser<K> {
        void release(K key);
    }
}
