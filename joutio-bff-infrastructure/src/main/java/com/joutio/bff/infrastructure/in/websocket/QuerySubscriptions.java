package com.joutio.bff.infrastructure.in.websocket;

import com.joutio.bff.application.query.Outgoing;
import com.joutio.bff.application.query.QuerySource;
import com.joutio.bff.application.query.Queries;
import jakarta.annotation.PreDestroy;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Pont des requêtes : <b>un seul</b> {@code subscriptionQuery} par destination STOMP et par pod, compté par références sur
 * les abonnements des sessions.
 *
 * <p>Les abonnements sont suivis <b>après</b> leur traitement par le broker ({@link QueryChannelConfiguration}) : un
 * abonné est déjà inscrit quand le pont lui parle, et ne manque donc aucun message.</p>
 *
 * <ul>
 *   <li>premier abonné du pod : ouverture, puis le résultat initial est diffusé à la destination ;</li>
 *   <li>abonné suivant : le pont lui rejoue, à lui seul, de quoi reconstituer la valeur courante (la dernière valeur
 *   complète d'une ressource et ses événements suivants, ou le dernier événement d'un flux d'agrégat) ;</li>
 *   <li>update : diffusé si sa version dépasse la dernière relayée ;</li>
 *   <li>dernier départ ({@code UNSUBSCRIBE} ou déconnexion) : fermeture après un court délai, pour qu'une liste qui
 *   défile ne rouvre pas les ressources qui reviennent à l'écran ;</li>
 *   <li>perte des fournisseurs (flux en erreur) : réouverture à délais croissants tant que la requête est tenue, puis le
 *   résultat initial comble le trou ;</li>
 *   <li>fin de la requête par le fournisseur ({@code complete}) : plus rien à relayer, pas de réouverture.</li>
 * </ul>
 *
 * <p>Le rejeu d'une ressource est borné : au-delà de {@value #MAX_REPLAY} messages, le pont relit la valeur
 * complète, qui remplace la valeur et les événements tenus.</p>
 *
 * <p>Les messages se préparent en parallèle (un flux d'agrégat peut enrichir les siens), mais partent dans l'ordre
 * des versions : chaque envoi attend le précédent. Un message en échec est journalisé et sauté.</p>
 */
@Component
public class QuerySubscriptions {

    static final int MAX_REPLAY = 64;

    private static final Logger logger = LoggerFactory.getLogger(QuerySubscriptions.class);
    private static final Duration FIRST_REOPEN = Duration.ofSeconds(1);
    private static final Duration MAX_REOPEN = Duration.ofSeconds(30);
    private static final Duration LINGER = Duration.ofSeconds(5);

    private final Queries queries;
    private final QueryGateway queryGateway;
    private final QuerySender sender;
    private final ScheduledExecutorService scheduler;
    private final Duration firstReopen;
    private final Duration maxReopen;
    private final Duration linger;

    /** Abonnements par session : sessionId → subscriptionId → destination. */
    private final Map<String, Map<String, String>> sessions = new ConcurrentHashMap<>();
    /** Relais ouverts par destination. */
    private final Map<String, Relay<?, ?>> relays = new ConcurrentHashMap<>();

    @Autowired
    public QuerySubscriptions(Queries queries, QueryGateway queryGateway, QuerySender sender) {
        this(queries, queryGateway, sender, FIRST_REOPEN, MAX_REOPEN, LINGER);
    }

    QuerySubscriptions(Queries queries, QueryGateway queryGateway, QuerySender sender, Duration firstReopen,
                      Duration maxReopen, Duration linger) {
        this.queries = queries;
        this.queryGateway = queryGateway;
        this.sender = sender;
        this.firstReopen = firstReopen;
        this.maxReopen = maxReopen;
        this.linger = linger;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "queries");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Abonnement inscrit par le broker. Une destination qui n'est pas une requête est ignorée. */
    public void subscribed(String sessionId, String subscriptionId, String destination) {
        queries.resolve(destination).ifPresent(target -> {
            String previous = sessions.computeIfAbsent(sessionId, _ -> new ConcurrentHashMap<>())
                    .put(subscriptionId, destination);
            if (previous != null) {
                release(previous);
            }
            acquire(target).replayTo(sessionId, subscriptionId);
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

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        relays.values().forEach(Relay::close);
        relays.clear();
        sessions.clear();
    }

    /** Destinations dont le pod tient un abonnement ouvert. */
    int openRelays() {
        return relays.size();
    }

    private Relay<?, ?> acquire(Queries.Target target) {
        boolean[] created = {false};
        Relay<?, ?> relay = relays.compute(target.destination(), (destination, existing) -> {
            Relay<?, ?> current = existing;
            if (current == null) {
                current = relayOf(target.source(), target.key(), destination);
                created[0] = true;
            }
            current.subscribers++;
            current.keep();
            return current;
        });
        if (created[0]) {
            relay.open();
        }
        return relay;
    }

    private void release(String destination) {
        Relay<?, ?>[] closing = {null};
        relays.computeIfPresent(destination, (key, relay) -> {
            if (--relay.subscribers > 0) {
                return relay;
            }
            if (linger.isZero()) {
                closing[0] = relay;
                return null;
            }
            relay.expireLater();
            return relay;
        });
        if (closing[0] != null) {
            closing[0].close();
        }
    }

    /** Fin du délai d'un relais sans abonné : fermé s'il n'a pas été repris entre-temps. */
    private void expire(String destination, Relay<?, ?> expiring) {
        Relay<?, ?>[] closing = {null};
        relays.computeIfPresent(destination, (key, relay) -> {
            if (relay != expiring || relay.subscribers > 0) {
                return relay;
            }
            closing[0] = relay;
            return null;
        });
        if (closing[0] != null) {
            closing[0].close();
        }
    }

    private <I, U> Relay<I, U> relayOf(QuerySource<I, U> source, String key, String destination) {
        return new Relay<>(source, key, destination);
    }

    /**
     * L'abonnement du pod à une destination. Les compteurs d'abonnés et le délai de fermeture sont gardés par
     * {@code relays.compute}.
     */
    private final class Relay<I, U> {

        private static final long NONE = Long.MIN_VALUE;

        private final QuerySource<I, U> source;
        private final String key;
        private final String destination;
        private int subscribers;
        private ScheduledFuture<?> expiry;

        private SubscriptionQueryResult<I, U> result;
        /** Messages rejoués à chaque nouvel abonné, dans l'ordre. */
        private final List<CompletableFuture<?>> replay = new ArrayList<>();
        /** Fin du dernier envoi : le suivant l'attend, pour garder l'ordre des versions. */
        private CompletableFuture<Void> sent = CompletableFuture.completedFuture(null);
        private long version = NONE;
        private int generation;
        private boolean closed;
        private boolean refreshing;
        private Duration backoff = firstReopen;

        Relay(QuerySource<I, U> source, String key, String destination) {
            this.source = source;
            this.key = key;
            this.destination = destination;
        }

        /** Repris par un abonné : le délai de fermeture en cours est annulé. */
        void keep() {
            if (expiry != null) {
                expiry.cancel(false);
                expiry = null;
            }
        }

        void expireLater() {
            try {
                expiry = scheduler.schedule(() -> expire(destination, this), linger.toMillis(),
                        TimeUnit.MILLISECONDS);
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
                result = queryGateway.subscriptionQuery(source.query(key), source.initialResponseType(),
                        source.updateResponseType());
            } catch (RuntimeException failure) {
                failed(current, failure);
                return;
            }
            result.initialResult().subscribe(
                    initial -> initial(current, initial),
                    failure -> failed(current, failure),
                    () -> opened(current));
            result.updates().subscribe(
                    update -> updated(current, update),
                    failure -> failed(current, failure),
                    () -> completed(current));
        }

        synchronized void close() {
            closed = true;
            generation++;
            cancel();
        }

        synchronized void replayTo(String sessionId, String subscriptionId) {
            replay.forEach(message -> send(message,
                    value -> sender.sendTo(sessionId, subscriptionId, destination, value)));
        }

        private synchronized void initial(int current, I initial) {
            if (current == generation) {
                source.initial(key, initial).forEach(this::relay);
            }
        }

        private synchronized void updated(int current, U update) {
            if (current == generation) {
                relay(source.update(key, update));
            }
        }

        /** Résultat initial reçu (ou vide) : l'abonnement est établi. */
        private synchronized void opened(int current) {
            if (current == generation) {
                backoff = firstReopen;
            }
        }

        private void relay(Outgoing outgoing) {
            long next = outgoing.version();
            if (next < version || (next == version && !outgoing.replaces())) {
                return;
            }
            if (outgoing.replaces()) {
                replay.clear();
            }
            replay.add(outgoing.message());
            if (next > version) {
                version = next;
                send(outgoing.message(), value -> sender.broadcast(destination, value));
            }
            if (replay.size() > MAX_REPLAY) {
                refresh();
            }
        }

        /** Relit la valeur complète, qui remplacera le rejeu ; une seule relecture à la fois. */
        private void refresh() {
            if (refreshing) {
                return;
            }
            refreshing = true;
            int current = generation;
            queryGateway.query(source.query(key), source.initialResponseType()).whenComplete((value, failure) -> {
                synchronized (this) {
                    refreshing = false;
                    if (failure != null) {
                        logger.warn("Query {} could not refresh its replay: {}", destination, failure.toString());
                    } else if (current == generation) {
                        source.initial(key, value).forEach(this::relay);
                    }
                }
            });
        }

        /** Envoie le message après les précédents ; rien s'il est {@code null}, journalisé s'il échoue. */
        private void send(CompletableFuture<?> message, Consumer<Object> delivery) {
            sent = sent.thenCompose(_ -> message.handle((value, failure) -> {
                if (failure != null) {
                    logger.warn("Query {} skipped a message: {}", destination, failure.toString());
                } else if (value != null) {
                    delivery.accept(value);
                }
                return null;
            }));
        }

        private synchronized void failed(int current, Throwable failure) {
            if (current != generation || closed) {
                return;
            }
            generation++;
            cancel();
            Duration delay = backoff;
            backoff = backoff.multipliedBy(2).compareTo(maxReopen) > 0 ? maxReopen : backoff.multipliedBy(2);
            logger.warn("Query {} lost its providers, reopening in {} ms: {}", destination, delay.toMillis(),
                    failure.toString());
            try {
                scheduler.schedule(this::open, delay.toMillis(), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException stopped) {
                // Pod en arrêt : les clients se réabonneront ailleurs.
            }
        }

        private synchronized void completed(int current) {
            if (current != generation) {
                return;
            }
            generation++;
            cancel();
            logger.debug("Query {} completed by its provider", destination);
        }

        private void cancel() {
            if (result != null) {
                result.cancel();
                result = null;
            }
        }
    }
}
