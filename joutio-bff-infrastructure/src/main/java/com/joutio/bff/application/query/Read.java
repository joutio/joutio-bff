package com.joutio.bff.application.query;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;

import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.BiFunction;

/**
 * Une lecture ponctuelle du catalogue : `GET /api/queries/<nom>?…`, non vivante (liste, page, calcul à la demande).
 * Ses paramètres sont un record, lié depuis l'URL et validé comme un corps de commande.
 *
 * <pre>{@code
 * @Bean Read<PlayerParams> playerBadges() {
 *     return Read.one("player-badges", PlayerParams.class, BadgeCollection.class)
 *             .query((user, params) -> new GetBadgeCollectionQuery(new PlayerIdentifier(params.userId())));
 * }
 * }</pre>
 *
 * <p>{@link Declaration#query} relaie <b>une</b> requête au service propriétaire, sans composition ni mapping ;
 * {@link Declaration#prepared} sert une lecture qui demande une donnée avant de lire, sans jamais bloquer. Tout joueur
 * connecté, sauf {@link #admin()}. Une lecture qui ne rend rien répond `204`.</p>
 *
 * @param <P> record des paramètres ({@link NoParams} sans paramètre)
 */
public final class Read<P> {

    /** Forme de la réponse : un record, une liste ou une page de recherche. */
    public enum Shape {
        ONE,
        LIST,
        PAGE
    }

    /** Les paramètres d'une lecture qui n'en a pas. */
    public record NoParams() {
    }

    @FunctionalInterface
    private interface Execution<P> {

        CompletionStage<?> run(QueryGateway queryGateway, String userId, P params);
    }

    private final String name;
    private final Class<P> paramsType;
    private final Shape shape;
    private final Class<?> responseType;
    private final Execution<P> execution;
    private final boolean admin;

    private Read(String name,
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

    public static <P> Declaration<P> one(String name, Class<P> paramsType, Class<?> responseType) {
        return new Declaration<>(name, paramsType, Shape.ONE, responseType);
    }

    public static <P> Declaration<P> list(String name, Class<P> paramsType, Class<?> elementType) {
        return new Declaration<>(name, paramsType, Shape.LIST, elementType);
    }

    public static <P> Declaration<P> page(String name, Class<P> paramsType, Class<?> elementType) {
        return new Declaration<>(name, paramsType, Shape.PAGE, elementType);
    }

    /** Une lecture dont il reste à dire comment elle se lit. */
    public static final class Declaration<P> {

        private final String name;
        private final Class<P> paramsType;
        private final Shape shape;
        private final Class<?> responseType;

        private Declaration(String name, Class<P> paramsType, Shape shape, Class<?> responseType) {
            this.name = name;
            this.paramsType = paramsType;
            this.shape = shape;
            this.responseType = responseType;
        }

        /** Relais d'une requête : la fabrique la construit au nom du joueur connecté, sans I/O. */
        public Read<P> query(BiFunction<String, P, ?> factory) {
            ResponseType<?> type = switch (shape) {
                case ONE -> QueryResponseTypes.instanceOf(responseType);
                case LIST -> QueryResponseTypes.multipleInstancesOf(responseType);
                case PAGE -> QueryResponseTypes.searchResponseOf(responseType);
            };
            Execution<P> execution = (queryGateway, userId, params) ->
                    queryGateway.query(factory.apply(userId, params), type);
            return new Read<>(name, paramsType, shape, responseType, execution, false);
        }

        /** Une lecture préparée par la fabrique, en asynchrone. */
        public Read<P> prepared(BiFunction<String, P, ? extends CompletionStage<?>> factory) {
            Execution<P> execution = (_, userId, params) -> factory.apply(userId, params);
            return new Read<>(name, paramsType, shape, responseType, execution, false);
        }
    }

    /** La même lecture, réservée aux administrateurs. */
    public Read<P> admin() {
        return new Read<>(name, paramsType, shape, responseType, execution, true);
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

    CompletionStage<?> run(QueryGateway queryGateway, String userId, P params) {
        return execution.run(queryGateway, userId, params);
    }
}
