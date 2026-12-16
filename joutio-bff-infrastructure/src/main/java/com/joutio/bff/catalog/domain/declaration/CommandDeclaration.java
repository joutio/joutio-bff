package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.shared.domain.model.Caller;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Une commande du catalogue (ADR 0002) : {@code POST /api/commands/<nom>} avec son corps, envoyée telle quelle au
 * service propriétaire, au nom du joueur connecté.
 *
 * <pre>{@code
 * @Bean CommandDeclaration<AcceptRoomInvitationRequest> acceptRoomInvitation() {
 *     return CommandDeclaration.of("accept-room-invitation", AcceptRoomInvitationRequest.class,
 *             (user, body) -> body.toCommand(user));
 * }
 * }</pre>
 *
 * <p>La fabrique de {@link #of} ne fait aucun I/O. Une commande qui demande une donnée à préparer (le Premium du
 * demandeur, par exemple) se déclare par {@link #prepared} : sa fabrique renvoie un futur, sans jamais bloquer. Une
 * préparation plus lourde (limites, blocages) garde un handler dédié.</p>
 *
 * <p>{@link #admin()} réserve la commande aux administrateurs ({@code ROLE_ADMIN} du jeton, règle locale) : la console
 * l'envoie au nom de l'admin, et l'agrégat applique ses invariants.</p>
 *
 * @param <B> corps de la requête, un {@code XxxRequest} ({@link Void} sans corps)
 */
public final class CommandDeclaration<B> {

    private final String name;
    private final Class<B> bodyType;
    private final BiFunction<Caller, B, ? extends CompletionStage<?>> factory;
    private final boolean admin;
    private final Function<String, ? extends CompletionStage<?>> after;

    private CommandDeclaration(String name,
                               Class<B> bodyType,
                               BiFunction<Caller, B, ? extends CompletionStage<?>> factory,
                               boolean admin) {
        this(name, bodyType, factory, admin, null);
    }

    private CommandDeclaration(String name,
                               Class<B> bodyType,
                               BiFunction<Caller, B, ? extends CompletionStage<?>> factory,
                               boolean admin,
                               Function<String, ? extends CompletionStage<?>> after) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid command name " + name);
        }
        this.name = name;
        this.bodyType = Objects.requireNonNull(bodyType);
        this.factory = Objects.requireNonNull(factory);
        this.admin = admin;
        this.after = after;
    }

    public static <B> CommandDeclaration<B> of(String name, Class<B> bodyType, BiFunction<String, B, ?> factory) {
        return new CommandDeclaration<>(name, bodyType,
                (caller, body) -> CompletableFuture.completedFuture(factory.apply(caller.userId(), body)), false);
    }

    /** Une commande sans corps : seul le joueur connecté la paramètre. */
    public static CommandDeclaration<Void> of(String name, Function<String, ?> factory) {
        return of(name, Void.class, (user, _) -> factory.apply(user));
    }

    /** Une commande dont la fabrique prépare une donnée en asynchrone, sans bloquer. */
    public static <B> CommandDeclaration<B> prepared(String name, Class<B> bodyType,
                                          BiFunction<String, B, ? extends CompletionStage<?>> factory) {
        return new CommandDeclaration<>(name, bodyType, (caller, body) -> factory.apply(caller.userId(), body), false);
    }

    /**
     * Une commande préparée qui dépend aussi du rôle de l'appelant : un administrateur agit en staff dans les commandes
     * de l'atelier (avenant du 2026-12-02 de l'ADR 0002).
     */
    public static <B> CommandDeclaration<B> preparedFor(String name,
                                             Class<B> bodyType,
                                             BiFunction<Caller, B, ? extends CompletionStage<?>> factory) {
        return new CommandDeclaration<>(name, bodyType, factory, false);
    }

    /** La même commande, réservée aux administrateurs. */
    public CommandDeclaration<B> admin() {
        return new CommandDeclaration<>(name, bodyType, factory, true, after);
    }

    /**
     * La même commande, dont la réponse attend en plus cette étape, lancée avec l'appelant une fois la commande
     * acceptée (la suppression de compte attend que identity l'ait projetée).
     */
    public CommandDeclaration<B> then(Function<String, ? extends CompletionStage<?>> after) {
        return new CommandDeclaration<>(name, bodyType, factory, admin, after);
    }

    /** L'étape qui suit la commande acceptée, au nom de cet appelant ; immédiate sans {@link #then}. */
    public CompletionStage<?> after(Caller caller) {
        return after == null ? CompletableFuture.completedFuture(null) : after.apply(caller.userId());
    }

    public boolean adminOnly() {
        return admin;
    }

    public String name() {
        return name;
    }

    public Class<B> bodyType() {
        return bodyType;
    }

    public boolean hasBody() {
        return bodyType != Void.class;
    }

    /** La commande Axon, au nom de cet appelant. */
    public CompletionStage<?> command(Caller caller, B body) {
        return factory.apply(caller, body);
    }
}
