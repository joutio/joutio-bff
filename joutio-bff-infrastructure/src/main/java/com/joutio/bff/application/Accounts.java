package com.joutio.bff.application;

import com.joutio.identity.domain.model.UserResponse;
import com.joutio.identity.domain.query.UserQuery;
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
 * par joueur, ouvert à sa première requête, tenu à jour par la valeur entière du compte, émise par identity à chaque
 * écriture (suspension, réintégration, suppression, Premium), et fermé après {@value #IDLE_MINUTES} min sans requête.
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
     * Le compte du joueur : immédiat s'il est déjà suivi, sinon dès la valeur initiale. Échoue avec
     * {@code UserNotFoundProblem} si identity ne le connaît pas.
     */
    public CompletableFuture<UserResponse> current(String userId) {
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
        SubscriptionQueryResult<UserResponse, UserResponse> result;
        try {
            result = queryGateway.subscriptionQuery(
                    new UserQuery.GetUserQuery(entry.userId),
                    QueryResponseTypes.instanceOf(UserResponse.class),
                    QueryResponseTypes.instanceOf(UserResponse.class));
        } catch (RuntimeException failure) {
            entry.failed(failure);
            return;
        }
        entry.result = result;
        result.initialResult().subscribe(entry::initial, entry::failed);
        result.updates().subscribe(entry::update, entry::failed, entry::lost);
    }

    /** L'abonnement d'un joueur et la dernière valeur de son compte. */
    private final class Entry {

        private final String userId;
        private final CompletableFuture<UserResponse> initial = new CompletableFuture<>();
        private volatile CompletableFuture<UserResponse> ready = initial;
        private volatile long lastUse;
        private SubscriptionQueryResult<UserResponse, UserResponse> result;
        private UserResponse value;
        /** Dernière valeur reçue avant la valeur initiale. */
        private UserResponse pending;

        Entry(String userId) {
            this.userId = userId;
        }

        synchronized void initial(UserResponse response) {
            value = newest(response, pending);
            pending = null;
            publish();
        }

        /** Valeur entière émise par identity à chaque écriture du compte : seule une version supérieure la remplace. */
        synchronized void update(UserResponse response) {
            if (value == null) {
                pending = newest(pending, response);
                return;
            }
            value = newest(value, response);
            publish();
        }

        private static UserResponse newest(UserResponse current, UserResponse candidate) {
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
