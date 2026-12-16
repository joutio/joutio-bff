package com.joutio.bff.catalog.domain.declaration;

import com.fasterxml.jackson.databind.util.RawValue;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;

import java.util.Objects;
import java.util.function.Function;

/**
 * Une ressource du catalogue (ADR 0002), relayée sans transformation : sa valeur, puis chaque nouvelle valeur entière
 * poussée par la projection, toutes en {@link QueryValue}. La requête attend le record de contrat, comme tout appelant
 * Axon ; le BFF relaie son JSON tel que le service l'a sérialisé ({@code BusSerializer#payloadJson}, sans le lier ni le
 * réécrire : avenant du 2026-12-01, point 3), en {@link RawValue} que Jackson écrit tel quel.
 *
 * <pre>{@code
 * @Bean SubscribableQueryDeclaration<Topic> topic() {
 *     return SubscribableQueryDeclaration.of("topic", GetTopicQuery::new, Topic.class)
 *             .access(Access.AUTHENTICATED);
 * }
 * }</pre>
 *
 * <p>Le {@code @QueryHandler} du service propriétaire renvoie le record (ou {@code null} s'il n'existe pas encore), la
 * projection émet le record après chaque changement et termine la requête quand la ressource est supprimée. Lecture
 * {@code GET /api/queries/<nom>/{clé}}, abonnement {@code /topic/queries/<nom>/{clé}}.</p>
 *
 * @param <R> record de contrat de la ressource (type OpenAPI et type de réponse attendu), jamais désérialisé par le BFF
 */
public final class SubscribableQueryDeclaration<R> {

    public static final String DESTINATION_PREFIX = "/topic/queries/";

    private final String name;
    private final Function<String, ?> query;
    private final Class<R> responseType;
    private final ResponseType<R> valueType;
    private final Access access;

    private SubscribableQueryDeclaration(String name,
                                         Function<String, ?> query,
                                         Class<R> responseType,
                                         Access access) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid query name " + name);
        }
        this.name = name;
        this.query = Objects.requireNonNull(query);
        this.responseType = Objects.requireNonNull(responseType);
        this.valueType = QueryResponseTypes.instanceOf(responseType);
        this.access = Objects.requireNonNull(access);
    }

    /** Une ressource, fermée à tous tant que {@link #access(Access)} ne déclare pas sa règle. */
    public static <R> SubscribableQueryDeclaration<R> of(String name,
                                                         Function<String, ?> query,
                                                         Class<R> responseType) {
        return new SubscribableQueryDeclaration<>(name, query, responseType, Access.NONE);
    }

    public SubscribableQueryDeclaration<R> access(Access rule) {
        return new SubscribableQueryDeclaration<>(name, query, responseType, rule);
    }

    public String name() {
        return name;
    }

    /** Record de contrat, pour l'OpenAPI et le catalogue. */
    public Class<R> responseType() {
        return responseType;
    }

    /** Préfixe de la destination STOMP, terminé par {@code /} ; la clé le suit, sans {@code /}. */
    public String destinationPrefix() {
        return DESTINATION_PREFIX + name + "/";
    }

    /** Règle d'accès sur le joueur connecté, évaluée avant l'abonnement : <b>locale, sans I/O</b>. */
    public boolean canSubscribe(SessionPlayer player, String key) {
        return access.allows(player, key);
    }

    /** Requête envoyée au service propriétaire pour cette clé (abonnement et lecture). */
    public Object query(String key) {
        return query.apply(key);
    }

    /** Type attendu du bus : le record de contrat, pour la valeur initiale comme pour les mises à jour. */
    public ResponseType<R> valueType() {
        return valueType;
    }

    /** La valeur d'une ressource, le JSON du record tel que sérialisé par le service propriétaire. */
    public QueryValue<RawValue> value(String key, String json) {
        return new QueryValue<>(name, key, RawJsonVersion.of(json), new RawValue(json));
    }

    /** La ressource supprimée : une valeur vide, à la version qui suit la dernière connue. */
    public QueryValue<RawValue> deleted(String key, long lastVersion) {
        return new QueryValue<>(name, key, lastVersion + 1, null);
    }
}
