package com.joutio.bff.application.query;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Une ressource du catalogue (ADR 0002), relayée sans transformation : sa valeur, puis chaque nouvelle valeur entière
 * poussée par la projection, toutes en {@link QueryValue}.
 *
 * <pre>{@code
 * @Bean Query<Topic> topic() {
 *     return Query.of("topic", GetTopicQuery::new, Topic.class, Topic::version)
 *             .access(Access.AUTHENTICATED);
 * }
 * }</pre>
 *
 * <p>Le {@code @QueryHandler} du service propriétaire renvoie le record (ou {@code null} s'il n'existe pas encore), la
 * projection émet le record après chaque changement et termine la requête quand la ressource est supprimée. Lecture
 * {@code GET /api/queries/<nom>/{clé}}, abonnement {@code /topic/queries/<nom>/{clé}}.</p>
 *
 * @param <R> record de la ressource
 */
public final class Query<R> {

    public static final String DESTINATION_PREFIX = "/topic/queries/";

    private final String name;
    private final Function<String, ?> query;
    private final Class<R> responseType;
    private final ToLongFunction<R> version;
    private final Access access;

    private Query(String name,
                  Function<String, ?> query,
                  Class<R> responseType,
                  ToLongFunction<R> version,
                  Access access) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid query name " + name);
        }
        this.name = name;
        this.query = Objects.requireNonNull(query);
        this.responseType = Objects.requireNonNull(responseType);
        this.version = Objects.requireNonNull(version);
        this.access = Objects.requireNonNull(access);
    }

    /** Une ressource, fermée à tous tant que {@link #access(Access)} ne déclare pas sa règle. */
    public static <R> Query<R> of(String name,
                                  Function<String, ?> query,
                                  Class<R> responseType,
                                  ToLongFunction<R> version) {
        return new Query<>(name, query, responseType, version, Access.NONE);
    }

    public Query<R> access(Access rule) {
        return new Query<>(name, query, responseType, version, rule);
    }

    public String name() {
        return name;
    }

    public Class<R> responseType() {
        return responseType;
    }

    /** Préfixe de la destination STOMP, terminé par {@code /} ; la clé le suit, sans {@code /}. */
    public String destinationPrefix() {
        return DESTINATION_PREFIX + name + "/";
    }

    /** Règle d'accès, évaluée avant l'abonnement : <b>locale, sans I/O</b>. */
    public boolean canSubscribe(String userId, String key) {
        return access.allows(userId, key);
    }

    /** Requête envoyée au service propriétaire pour cette clé (abonnement et lecture). */
    public Object query(String key) {
        return query.apply(key);
    }

    /** Type de la valeur initiale comme des suivantes. */
    public ResponseType<R> valueType() {
        return QueryResponseTypes.instanceOf(responseType);
    }

    /** La valeur d'une ressource. */
    public QueryValue<R> value(String key, R response) {
        return new QueryValue<>(name, key, version.applyAsLong(response), response);
    }

    /** La ressource supprimée : une valeur vide, à la version qui suit la dernière connue. */
    public QueryValue<R> deleted(String key, long lastVersion) {
        return new QueryValue<>(name, key, lastVersion + 1, null);
    }
}
