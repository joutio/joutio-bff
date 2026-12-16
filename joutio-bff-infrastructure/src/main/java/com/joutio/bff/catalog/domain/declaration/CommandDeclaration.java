package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.account.domain.model.SessionPlayer;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Une commande du catalogue (ADR 0002) : {@code POST /api/commands/<nom>} avec son corps, envoyée telle quelle au
 * service propriétaire, au nom du joueur connecté ({@link SessionPlayer}).
 *
 * <pre>{@code
 * @Bean CommandDeclaration<AcceptRoomInvitationRequest> acceptRoomInvitation() {
 *     return CommandDeclaration.of("accept-room-invitation", AcceptRoomInvitationRequest.class,
 *             (session, body) -> body.toCommand(session));
 * }
 * }</pre>
 *
 * <p>La fabrique de {@link #of} ne fait aucun I/O. Une commande qui demande une donnée à préparer (une limite du plan,
 * le sujet visé) se déclare par {@link #prepared} : sa fabrique renvoie un futur, sans jamais bloquer. Le joueur
 * connecté porte son rôle {@code ROLE_ADMIN} et son Premium.</p>
 *
 * <p>{@link #admin()} réserve la commande aux administrateurs ({@code ROLE_ADMIN} du jeton, règle locale) : la console
 * l'envoie au nom de l'admin, et l'agrégat applique ses invariants.</p>
 *
 * @param <B> corps de la requête, un {@code XxxRequest} ({@link Void} sans corps)
 */
public final class CommandDeclaration<B> {

    private final String name;
    private final Class<B> bodyType;
    private final BiFunction<SessionPlayer, B, ? extends CompletionStage<?>> factory;
    private final boolean admin;
    private final Function<SessionPlayer, ? extends CompletionStage<?>> after;

    private CommandDeclaration(String name,
                               Class<B> bodyType,
                               BiFunction<SessionPlayer, B, ? extends CompletionStage<?>> factory,
                               boolean admin,
                               Function<SessionPlayer, ? extends CompletionStage<?>> after) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid command name " + name);
        }
        this.name = name;
        this.bodyType = Objects.requireNonNull(bodyType);
        this.factory = Objects.requireNonNull(factory);
        this.admin = admin;
        this.after = Objects.requireNonNull(after);
    }

    public static <B> CommandDeclaration<B> of(String name,
                                               Class<B> bodyType,
                                               BiFunction<SessionPlayer, B, ?> factory) {
        return new CommandDeclaration<>(
                name,
                bodyType,
                (player, body) -> CompletableFuture.completedFuture(factory.apply(player, body)),
                false,
                CommandDeclaration::immediately);
    }

    /** Une commande sans corps : seul le joueur connecté la paramètre. */
    public static CommandDeclaration<Void> of(String name, Function<SessionPlayer, ?> factory) {
        return of(name, Void.class, (player, _) -> factory.apply(player));
    }

    /** Une commande dont la fabrique prépare une donnée en asynchrone, sans bloquer. */
    public static <B> CommandDeclaration<B> prepared(String name,
                                                     Class<B> bodyType,
                                                     BiFunction<SessionPlayer, B, ? extends CompletionStage<?>> factory) {
        return new CommandDeclaration<>(name, bodyType, factory, false, CommandDeclaration::immediately);
    }

    /** La même commande, réservée aux administrateurs. */
    public CommandDeclaration<B> admin() {
        return new CommandDeclaration<>(name, bodyType, factory, true, after);
    }

    /**
     * La même commande, dont la réponse attend en plus cette étape, lancée avec le joueur connecté une fois la
     * commande acceptée (la suppression de compte attend que identity l'ait projetée).
     */
    public CommandDeclaration<B> then(Function<SessionPlayer, ? extends CompletionStage<?>> after) {
        return new CommandDeclaration<>(name, bodyType, factory, admin, after);
    }

    /** L'étape qui suit la commande acceptée, au nom de ce joueur ; immédiate sans {@link #then}. */
    public CompletionStage<?> after(SessionPlayer player) {
        return after.apply(player);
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

    /** La commande Axon, au nom de ce joueur. */
    public CompletionStage<?> command(SessionPlayer player, B body) {
        return factory.apply(player, body);
    }

    private static CompletionStage<?> immediately(SessionPlayer player) {
        return CompletableFuture.completedFuture(null);
    }
}
