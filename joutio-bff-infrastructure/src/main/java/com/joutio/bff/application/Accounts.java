package com.joutio.bff.application;

import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import jakarta.annotation.PreDestroy;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Comptes des joueurs actifs sur ce pod, tels qu'identity les sert ({@link UserQuery.GetUserQuery}) : un abonnement
 * par joueur, ouvert à sa première requête, tenu à jour par les {@link UserEvent} d'identity, qui portent chacun le
 * compte entier (suspension, réintégration, suppression, Premium), et fermé après {@value #IDLE_MINUTES} min sans
 * requête.
 *
 * <p>Une fois la valeur initiale reçue, {@link #current(String)} répond sans aucun appel. Un abonnement perdu ou en
 * échec est retiré : la requête suivante le rouvre.</p>
 */
@Component
public class Accounts {

    static final int IDLE_MINUTES = 10;

    private static final Logger logger = LoggerFactory.getLogger(Accounts.class);

    private final QueryGateway queryGateway;
    private final Clock clock;
    private final Duration idle;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final ScheduledExecutorService sweeper = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "accounts-sweeper");
        thread.setDaemon(true);
        return thread;
    });

    @Autowired
    public Accounts(QueryGateway queryGateway) {
        this(queryGateway, Clock.systemUTC(), Duration.ofMinutes(IDLE_MINUTES));
        sweeper.scheduleWithFixedDelay(this::sweep, 1, 1, TimeUnit.MINUTES);
    }

    Accounts(QueryGateway queryGateway, Clock clock, Duration idle) {
        this.queryGateway = queryGateway;
        this.clock = clock;
        this.idle = idle;
    }

    /**
     * Le compte du joueur : immédiat s'il est déjà suivi, sinon dès la valeur initiale ; {@code null} si identity ne
     * le connaît pas.
     */
    public CompletableFuture<User> current(String userId) {
        boolean[] created = {false};
        Entry entry = entries.computeIfAbsent(userId, id -> {
            created[0] = true;
            return new Entry(id);
        });
        entry.lastUse = clock.millis();
        if (created[0]) {
            open(entry);
        }
        return entry.ready;
    }

    /** Ferme les abonnements des joueurs sans requête depuis le délai d'inactivité. */
    void sweep() {
        long threshold = clock.millis() - idle.toMillis();
        entries.values().removeIf(entry -> {
            if (entry.lastUse >= threshold) {
                return false;
            }
            entry.cancel();
            return true;
        });
    }

    int tracked() {
        return entries.size();
    }

    @PreDestroy
    public void shutdown() {
        sweeper.shutdownNow();
        entries.values().forEach(Entry::cancel);
        entries.clear();
    }

    /** Ouvre l'abonnement hors de la map : un échec immédiat retire l'entrée sans la modifier en cours de calcul. */
    private void open(Entry entry) {
        SubscriptionQueryResult<User, EventEnvelope> result;
        try {
            result = queryGateway.subscriptionQuery(
                    new UserQuery.GetUserQuery(entry.userId),
                    QueryResponseTypes.instanceOf(User.class),
                    QueryResponseTypes.instanceOf(EventEnvelope.class));
        } catch (RuntimeException failure) {
            entry.failed(failure);
            return;
        }
        entry.result = result;
        // Un compte inconnu n'a pas de valeur initiale : l'abonnement se termine sans elle.
        result.initialResult().subscribe(entry::initial, entry::failed, entry::opened);
        result.updates().subscribe(entry::update, entry::failed, entry::lost);
    }

    /** L'abonnement d'un joueur et la dernière valeur de son compte. */
    private final class Entry {

        private final String userId;
        private final CompletableFuture<User> initial = new CompletableFuture<>();
        private volatile CompletableFuture<User> ready = initial;
        private volatile long lastUse;
        private SubscriptionQueryResult<User, EventEnvelope> result;
        private User value;
        /** Dernier compte reçu avant la valeur initiale. */
        private User pending;
        private boolean loaded;

        Entry(String userId) {
            this.userId = userId;
        }

        synchronized void initial(User user) {
            value = newest(user, pending);
            pending = null;
            loaded = true;
            publish();
        }

        synchronized void opened() {
            if (!loaded) {
                initial(null);
            }
        }

        /** Chaque événement porte le compte entier : seule une version supérieure remplace la valeur. */
        synchronized void update(EventEnvelope envelope) {
            if (!(envelope.payload() instanceof UserEvent event)) {
                return;
            }
            if (!loaded) {
                pending = newest(pending, event.user());
                return;
            }
            value = newest(value, event.user());
            publish();
        }

        private static User newest(User current, User candidate) {
            if (current == null) {
                return candidate;
            }
            return candidate != null && candidate.version() > current.version() ? candidate : current;
        }

        /** Rend la valeur courante disponible sans attente. */
        private void publish() {
            initial.complete(value);
            ready = CompletableFuture.completedFuture(value);
        }

        void failed(Throwable failure) {
            logger.debug("Account subscription of {} failed: {}", userId, failure.toString());
            initial.completeExceptionally(failure);
            drop();
        }

        void lost() {
            drop();
        }

        private void drop() {
            entries.remove(userId, this);
            cancel();
        }

        void cancel() {
            if (result != null) {
                result.cancel();
            }
        }
    }
}
