package com.joutio.bff.application.query;

import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Une ressource du catalogue (ADR 0002 et son avenant du 2026-12-01), relayée sans transformation. Deux formes :
 * <ul>
 *   <li>ressource unitaire, {@link #of(String, Function, Class, ToLongFunction)} : sa valeur, puis chaque nouvelle valeur
 *   entière émise par la projection, toutes en {@link QueryValue} ;</li>
 *   <li>ressource poussée par événements, {@link #events(String, Function, Class, ToLongFunction, Class)} : sa valeur, puis ses
 *   événements ({@code EventEnvelope<*EventResponse>}) en {@link QueryEvent} : les listes du propriétaire (entrées et
 *   sorties), et les ressources unitaires pas encore passées à la valeur entière ({@code vues-valeur-entiere}).</li>
 * </ul>
 *
 * <pre>{@code
 * @Bean Query<TopicResponse, TopicResponse> topic() {
 *     return Query.of("topic", GetTopicQuery::new, TopicResponse.class, TopicResponse::version)
 *             .access(Access.AUTHENTICATED);
 * }
 * }</pre>
 *
 * <p>Le {@code @QueryHandler} du service propriétaire renvoie le {@code *Response} (ou {@code null} s'il n'existe pas
 * encore). Lecture {@code GET /api/queries/<nom>/{clé}}, abonnement {@code /topic/queries/<nom>/{clé}}.</p>
 *
 * @param <R> {@code *Response} de la ressource
 * @param <E> ce que pousse la projection : le {@code *Response} lui-même (ressource unitaire), ou le
 *            {@code *EventResponse} de la liste (interface scellée)
 */
public final class Query<R, E> implements QuerySource<R, Object> {

    public static final String DESTINATION_PREFIX = "/topic/queries/";

    private static final Logger logger = LoggerFactory.getLogger(Query.class);
    private static final ResponseType<Object> EVENT = cast(QueryResponseTypes.instanceOf(EventEnvelope.class));

    private final String name;
    private final Function<String, ?> query;
    private final Class<R> responseType;
    private final ToLongFunction<R> version;
    private final Class<E> eventType;
    private final Access access;

    private Query(String name, Function<String, ?> query, Class<R> responseType, ToLongFunction<R> version,
                 Class<E> eventType, Access access) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid query name " + name);
        }
        this.name = name;
        this.query = Objects.requireNonNull(query);
        this.responseType = Objects.requireNonNull(responseType);
        this.version = Objects.requireNonNull(version);
        this.eventType = Objects.requireNonNull(eventType);
        this.access = Objects.requireNonNull(access);
    }

    /** Une ressource unitaire, fermée à tous tant que {@link #access(Access)} ne déclare pas sa règle. */
    public static <R> Query<R, R> of(String name, Function<String, ?> query, Class<R> responseType,
                                     ToLongFunction<R> version) {
        return new Query<>(name, query, responseType, version, responseType, Access.NONE);
    }

    /** Une ressource poussée par événements, fermée à tous tant que {@link #access(Access)} ne déclare pas sa règle. */
    public static <R, E> Query<R, E> events(String name, Function<String, ?> query, Class<R> responseType,
                                         ToLongFunction<R> version, Class<E> eventType) {
        if (eventType == responseType) {
            throw new IllegalArgumentException("An event query pushes events, not its value: " + name);
        }
        return new Query<>(name, query, responseType, version, eventType, Access.NONE);
    }

    public Query<R, E> access(Access rule) {
        return new Query<>(name, query, responseType, version, eventType, rule);
    }

    public String name() {
        return name;
    }

    public Class<R> responseType() {
        return responseType;
    }

    /** {@code true} : ressource unitaire, chaque mise à jour est la valeur entière. */
    public boolean whole() {
        return eventType == responseType;
    }

    /** {@code *EventResponse} d'une liste ; pour une ressource unitaire, son {@code *Response}. */
    public Class<E> eventType() {
        return eventType;
    }

    @Override
    public String destinationPrefix() {
        return DESTINATION_PREFIX + name + "/";
    }

    @Override
    public boolean canSubscribe(String userId, String key) {
        return access.allows(userId, key);
    }

    @Override
    public Object query(String key) {
        return query.apply(key);
    }

    @Override
    public ResponseType<R> initialResponseType() {
        return QueryResponseTypes.instanceOf(responseType);
    }

    @Override
    public ResponseType<Object> updateResponseType() {
        return whole() ? cast(QueryResponseTypes.instanceOf(responseType)) : EVENT;
    }

    /** La valeur complète d'une ressource. */
    public QueryValue<R> value(String key, R response) {
        return new QueryValue<>(name, key, version.applyAsLong(response), response);
    }

    @Override
    public List<Outgoing> initial(String key, R response) {
        if (response == null) {
            return List.of();
        }
        QueryValue<R> value = value(key, response);
        return List.of(new Outgoing(value.version(), true, CompletableFuture.completedFuture(value)));
    }

    @Override
    public Outgoing update(String key, Object update) {
        if (whole()) {
            if (!responseType.isInstance(update)) {
                logger.warn("Query {} ignored an update outside its contract: {}", name, update);
                return new Outgoing(-1, false, CompletableFuture.completedFuture(null));
            }
            QueryValue<R> value = value(key, responseType.cast(update));
            return new Outgoing(value.version(), true, CompletableFuture.completedFuture(value));
        }
        if (!(update instanceof EventEnvelope event)) {
            logger.warn("Query {} ignored an update outside its contract: {}", name, update);
            return new Outgoing(-1, false, CompletableFuture.completedFuture(null));
        }
        if (!eventType.isInstance(event.payload())) {
            // Événement hors contrat : rien n'est poussé, mais la version avance.
            logger.warn("Query {} ignored an event outside its contract: {}", name, event.eventType());
            return new Outgoing(event.sequenceNumber(), false, CompletableFuture.completedFuture(null));
        }
        Object payload = event.payload();
        QueryEvent message = new QueryEvent(name, key, event.sequenceNumber(), payload.getClass().getSimpleName(),
                payload);
        return new Outgoing(event.sequenceNumber(), false, CompletableFuture.completedFuture(message));
    }

    @SuppressWarnings("unchecked")
    private static ResponseType<Object> cast(ResponseType<?> type) {
        return (ResponseType<Object>) type;
    }
}
