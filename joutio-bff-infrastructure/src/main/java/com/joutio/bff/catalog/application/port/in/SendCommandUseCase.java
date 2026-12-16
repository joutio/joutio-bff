package com.joutio.bff.catalog.application.port.in;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Envoyer une commande du catalogue ({@code POST /api/commands/<nom>}). */
@PrimaryPort
public interface SendCommandUseCase {

    /**
     * La commande déclarée sous ce nom, que le joueur connecté peut envoyer ; inconnue ({@code UNKNOWN_COMMAND}) ou réservée
     * aux administrateurs ({@code COMMAND_FORBIDDEN}) sinon.
     */
    CommandDeclaration<?> command(String name, SessionPlayer player);

    /** Prépare la commande depuis le corps déjà lu et validé, l'envoie et rend l'id de l'agrégat créé. */
    <B> CompletableFuture<CommandResult> send(CommandDeclaration<B> command, SessionPlayer player, @Nullable B body);
}
