package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;

import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.BiFunction;

/**
 * Une lecture ponctuelle du catalogue : `GET /api/queries/<nom>?…`, non vivante (liste, page, calcul à la demande).
 * Ses paramètres sont un record de premier niveau ({@code in/declaration/…/request/XxxRequest}), lié depuis l'URL et
 * validé comme un corps de commande ; il construit lui-même la requête qu'il nomme ({@code toQuery}).
 *
 * <pre>{@code
 * @Bean QueryDeclaration<GetBadgeCollectionRequest> playerBadges() {
 *     return QueryDeclaration.one("player-badges", GetBadgeCollectionRequest.class, BadgeCollection.class)
 *             .query((user, params) -> params.toQuery());
 * }
 * }</pre>
 *
 * <p>{@link Builder#query} relaie <b>une</b> requête au service propriétaire, sans composition ni mapping ;
 * {@link Builder#prepared} sert une lecture qui demande une donnée avant de lire, sans jamais bloquer. Tout joueur
 * connecté, sauf {@link #admin()}. Une lecture qui ne rend rien répond `204`.</p>
 *
 * @param <P> record des paramètres, un {@code XxxRequest} ({@link NoParams} sans paramètre)
 */
public final class QueryDeclaration<P> {

    /** Forme de la réponse : un record, une liste ou une page de recherche. */
    public enum Shape {
        ONE,
        LIST,
        PAGE
    }

    /** Les paramètres d'une lecture qui n'en a pas : la mécanique du catalogue, sans champ ni requête à construire. */
    public record NoParams() {
    }

    @FunctionalInterface
    private interface Execution<P> {

        CompletionStage<?> run(QueryGateway queryGateway, SessionPlayer player, P params);
    }

    private final String name;
    private final Class<P> paramsType;
    private final Shape shape;
    private final Class<?> responseType;
    private final Execution<P> execution;
    private final boolean admin;

    private QueryDeclaration(String name,
                             Class<P> paramsType,
                             Shape shape,
                             Class<?> responseType,
                             Execution<P> execution,
                             boolean admin) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid read name " + name);
        }
        this.name = name;
        this.paramsType = Objects.requireNonNull(paramsType);
        this.shape = Objects.requireNonNull(shape);
        this.responseType = Objects.requireNonNull(responseType);
        this.execution = Objects.requireNonNull(execution);
        this.admin = admin;
    }

    public static <P> Builder<P> one(String name, Class<P> paramsType, Class<?> responseType) {
        return new Builder<>(name, paramsType, Shape.ONE, responseType);
    }

    public static <P> Builder<P> list(String name, Class<P> paramsType, Class<?> elementType) {
        return new Builder<>(name, paramsType, Shape.LIST, elementType);
    }

    public static <P> Builder<P> page(String name, Class<P> paramsType, Class<?> elementType) {
        return new Builder<>(name, paramsType, Shape.PAGE, elementType);
    }

    /** Une lecture dont il reste à dire comment elle se lit. */
    public static final class Builder<P> {

        private final String name;
        private final Class<P> paramsType;
        private final Shape shape;
        private final Class<?> responseType;

        private Builder(String name, Class<P> paramsType, Shape shape, Class<?> responseType) {
            this.name = name;
            this.paramsType = paramsType;
            this.shape = shape;
            this.responseType = responseType;
        }

        /** Relais d'une requête : la fabrique la construit au nom du joueur connecté, sans I/O. */
        public QueryDeclaration<P> query(BiFunction<SessionPlayer, P, ?> factory) {
            ResponseType<?> type = switch (shape) {
                case ONE -> QueryResponseTypes.instanceOf(responseType);
                case LIST -> QueryResponseTypes.multipleInstancesOf(responseType);
                case PAGE -> QueryResponseTypes.searchResponseOf(responseType);
            };
            Execution<P> execution = (queryGateway, player, params) ->
                    queryGateway.query(factory.apply(player, params), type);
            return new QueryDeclaration<>(name, paramsType, shape, responseType, execution, false);
        }

        /** Une lecture préparée par la fabrique, en asynchrone. */
        public QueryDeclaration<P> prepared(BiFunction<SessionPlayer, P, ? extends CompletionStage<?>> factory) {
            Execution<P> execution = (_, player, params) -> factory.apply(player, params);
            return new QueryDeclaration<>(name, paramsType, shape, responseType, execution, false);
        }
    }

    /** La même lecture, réservée aux administrateurs. */
    public QueryDeclaration<P> admin() {
        return new QueryDeclaration<>(name, paramsType, shape, responseType, execution, true);
    }

    public String name() {
        return name;
    }

    public Class<P> paramsType() {
        return paramsType;
    }

    public Shape shape() {
        return shape;
    }

    /** Le type de la réponse, ou de ses éléments pour une liste et une page. */
    public Class<?> responseType() {
        return responseType;
    }

    public boolean adminOnly() {
        return admin;
    }

    /** La lecture, au nom du joueur connecté. */
    public CompletionStage<?> run(QueryGateway queryGateway, SessionPlayer player, P params) {
        return execution.run(queryGateway, player, params);
    }
}
