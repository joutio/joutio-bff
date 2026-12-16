package com.joutio.bff.catalog.domain.port.in;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.shared.domain.model.Caller;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Envoyer une commande du catalogue ({@code POST /api/commands/<nom>}). */
@PrimaryPort
public interface SendCommandUseCase {

    /**
     * La commande déclarée sous ce nom, que l'appelant peut envoyer ; inconnue ({@code UNKNOWN_COMMAND}) ou réservée
     * aux administrateurs ({@code COMMAND_FORBIDDEN}) sinon.
     */
    CommandDeclaration<?> command(String name, Caller caller);

    /** Prépare la commande depuis le corps déjà lu et validé, l'envoie et rend l'id de l'agrégat créé. */
    <B> CompletableFuture<CommandResult> send(CommandDeclaration<B> command, Caller caller, @Nullable B body);
}
