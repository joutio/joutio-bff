package com.joutio.bff.catalog.infrastructure.in.websocket;

import com.fasterxml.jackson.databind.util.RawValue;
import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryTarget;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.catalog.application.port.in.ResolveQueryUseCase;
import com.joutio.bff.catalog.infrastructure.support.RawJsonVersion;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PreDestroy;
import org.axonframework.messaging.ResultMessage;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.GenericSubscriptionQueryMessage;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryResponseMessage;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.axonframework.queryhandling.SubscriptionQueryUpdateMessage;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Pont des requêtes : <b>un seul</b> {@code subscriptionQuery} par destination STOMP et par pod, compté par références sur
 * les abonnements des sessions.
 *
 * <p>Les abonnements sont suivis <b>après</b> leur traitement par le broker ({@link QueryChannelConfiguration}) : un
 * abonné est déjà inscrit quand le pont lui parle, et ne manque donc aucun message. Le pont s'abonne par le
 * {@link QueryBus}, qui rend les messages : il relaie le JSON reçu du service ({@link BusSerializer}) sans désérialiser
 * le record.</p>
 *
 * <ul>
 *   <li>premier abonné du pod : ouverture, puis le résultat initial est diffusé à la destination ;</li>
 *   <li>abonné suivant : le pont lui renvoie, à lui seul, la dernière valeur relayée ;</li>
 *   <li>valeur suivante : diffusée si sa version dépasse la dernière relayée ;</li>
 *   <li>dernier départ ({@code UNSUBSCRIBE} ou déconnexion) : fermeture après un court délai, pour qu'une liste qui
 *   défile ne rouvre pas les ressources qui reviennent à l'écran ;</li>
 *   <li>perte des fournisseurs (flux en erreur) : réouverture à délais croissants tant que la requête est tenue, puis le
 *   résultat initial comble le trou ;</li>
 *   <li>fin de la requête par le fournisseur ({@code complete}, ressource supprimée) : une valeur vide est diffusée
 *   à la version suivante, sans réouverture.</li>
 * </ul>
 */
@Component
@PrimaryAdapter
public class QuerySubscriptions {

    private static final Logger logger = LoggerFactory.getLogger(QuerySubscriptions.class);
    private static final Duration FIRST_REOPEN = Duration.ofSeconds(1);
    private static final Duration MAX_REOPEN = Duration.ofSeconds(30);
    private static final Duration LINGER = Duration.ofSeconds(5);
    private static final Duration ENDED_RETENTION = Duration.ofMinutes(1);

    private final ResolveQueryUseCase queries;
    private final QueryBus queryBus;
    private final BusSerializer busSerializer;
    private final QuerySender sender;
    private final ScheduledExecutorService scheduler;
    private final Duration firstReopen;
    private final Duration maxReopen;
    private final Duration linger;
    private final MeterRegistry meterRegistry;

    private final SessionSubscriptions sessions;
    /** Relais ouverts par destination. */
    private final Map<String, Relay> relays = new ConcurrentHashMap<>();

    @Autowired
    public QuerySubscriptions(ResolveQueryUseCase queries, QueryBus queryBus, BusSerializer busSerializer, QuerySender sender,
                              MeterRegistry meterRegistry) {
        this(queries, queryBus, busSerializer, sender, meterRegistry, FIRST_REOPEN, MAX_REOPEN, LINGER);
    }

    QuerySubscriptions(ResolveQueryUseCase queries, QueryBus queryBus, BusSerializer busSerializer, QuerySender sender,
                      MeterRegistry meterRegistry, Duration firstReopen, Duration maxReopen, Duration linger) {
        this.queries = queries;
        this.queryBus = queryBus;
        this.busSerializer = busSerializer;
        this.sender = sender;
        this.meterRegistry = meterRegistry;
        this.firstReopen = firstReopen;
        this.maxReopen = maxReopen;
        this.linger = linger;
        Gauge.builder("joutio.bff.live.relays", relays, Map::size)
                .description("Relais de requêtes vivantes ouverts sur ce pod")
                .register(meterRegistry);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "queries");
            thread.setDaemon(true);
            return thread;
        });
        this.sessions = new SessionSubscriptions(scheduler, ENDED_RETENTION);
    }

    /** Abonnement inscrit par le broker. Une destination qui n'est pas une requête est ignorée. */
    public void subscribed(String sessionId, String subscriptionId, String destination) {
        queries.resolve(destination).ifPresent(target -> {
            if (sessions.subscribe(sessionId, subscriptionId, destination, this::release)) {
                acquire(target).replayTo(sessionId, subscriptionId);
            }
        });
    }

    public void unsubscribed(String sessionId, String subscriptionId) {
        sessions.unsubscribe(sessionId, subscriptionId, this::release);
    }

    public void disconnected(String sessionId) {
        sessions.end(sessionId, this::release);
    }

    /** Fermeture de socket sans trame {@code DISCONNECT} (client tué, réseau coupé) : libère ses relais. */
    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        if (event.getSessionId() != null) {
            disconnected(event.getSessionId());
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

    private Relay acquire(QueryTarget target) {
        boolean[] created = {false};
        Relay relay = relays.compute(target.destination(), (destination, existing) -> {
            Relay current = existing;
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
        Relay[] closing = {null};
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
    private void expire(String destination, Relay expiring) {
        Relay[] closing = {null};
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

    private Relay relayOf(SubscribableQueryDeclaration<?> source, String key, String destination) {
        return new Relay(source, key, destination);
    }

    private static QueryValue<RawValue> value(SubscribableQueryDeclaration<?> source, String key, String json) {
        return new QueryValue<>(source.name(), key, RawJsonVersion.of(json), new RawValue(json));
    }

    private static QueryValue<RawValue> deleted(SubscribableQueryDeclaration<?> source, String key, long lastVersion) {
        return new QueryValue<>(source.name(), key, lastVersion + 1, null);
    }

    /**
     * L'abonnement du pod à une destination. Les compteurs d'abonnés et le délai de fermeture sont gardés par
     * {@code relays.compute}.
     */
    private final class Relay {

        private final SubscribableQueryDeclaration<?> source;
        private final String key;
        private final String destination;
        private final Timer relayTimer;
        private int subscribers;
        private ScheduledFuture<?> expiry;

        private SubscriptionQueryResult<? extends ResultMessage<?>, ? extends ResultMessage<?>> result;
        /** Dernière valeur relayée, renvoyée à chaque nouvel abonné ; {@code null} avant la première. */
        private QueryValue<RawValue> last;
        private int generation;
        private boolean closed;
        private Duration backoff = firstReopen;

        Relay(SubscribableQueryDeclaration<?> source, String key, String destination) {
            this.source = source;
            this.key = key;
            this.destination = destination;
            this.relayTimer = Timer.builder("joutio.bff.live.relay")
                    .description("Durée de relais d'une mise à jour de requête vivante vers STOMP")
                    .tag("query", source.name())
                    .register(meterRegistry);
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
                result = subscribe(source);
            } catch (RuntimeException failure) {
                failed(current, failure);
                return;
            }
            result.initialResult().subscribe(
                    value -> received(current, value),
                    failure -> failed(current, failure),
                    () -> opened(current));
            result.updates().subscribe(
                    value -> received(current, value),
                    failure -> failed(current, failure),
                    () -> completed(current));
        }

        synchronized void close() {
            closed = true;
            generation++;
            cancel();
        }

        synchronized void replayTo(String sessionId, String subscriptionId) {
            if (last != null) {
                sender.sendTo(sessionId, subscriptionId, destination, last);
            }
        }

        private <R> SubscriptionQueryResult<QueryResponseMessage<R>, SubscriptionQueryUpdateMessage<R>> subscribe(
                SubscribableQueryDeclaration<R> query) {
            ResponseType<R> valueType = QueryResponseTypes.instanceOf(query.responseType());
            return queryBus.subscriptionQuery(new GenericSubscriptionQueryMessage<>(query.query(key),
                    valueType, valueType));
        }

        /** Valeur initiale ou mise à jour : relayée en JSON, ignorée si la ressource n'existe pas (encore). */
        private synchronized void received(int current, ResultMessage<?> message) {
            if (current != generation) {
                return;
            }
            if (message.isExceptional()) {
                failed(current, message.exceptionResult());
                return;
            }
            String json = busSerializer.payloadJson(message);
            if (json != null) {
                relay(QuerySubscriptions.value(source, key, json));
            }
        }

        /** Résultat initial reçu (ou vide) : l'abonnement est établi. */
        private synchronized void opened(int current) {
            if (current == generation) {
                backoff = firstReopen;
            }
        }

        private void relay(QueryValue<RawValue> value) {
            if (last != null && value.version() <= last.version()) {
                return;
            }
            last = value;
            relayTimer.record(() -> sender.broadcast(destination, value));
        }

        private synchronized void failed(int current, Throwable failure) {
            if (current != generation || closed) {
                return;
            }
            generation++;
            cancel();
            Duration delay = backoff;
            backoff = backoff.multipliedBy(2).compareTo(maxReopen) > 0 ? maxReopen : backoff.multipliedBy(2);
            logger.warn("SubscribableQueryDeclaration {} lost its providers, reopening in {} ms: {}", destination, delay.toMillis(),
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
            logger.debug("SubscribableQueryDeclaration {} completed by its provider", destination);
            if (last != null && last.payload() != null) {
                relay(QuerySubscriptions.deleted(source, key, last.version()));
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
