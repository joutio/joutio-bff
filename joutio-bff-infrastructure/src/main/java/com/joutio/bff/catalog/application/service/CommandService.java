package com.joutio.bff.catalog.application.service;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.application.port.in.SendCommandUseCase;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Catalogue des commandes du BFF : trouve la commande déclarée, la prépare depuis le corps validé et l'envoie. */
@Service
public class CommandService implements SendCommandUseCase {

    private final Map<String, CommandDeclaration<?>> commands = new HashMap<>();
    private final CatalogBusPort bus;

    public CommandService(List<CommandDeclaration<?>> commands, CatalogBusPort bus) {
        this.bus = bus;
        for (CommandDeclaration<?> command : commands) {
            if (this.commands.putIfAbsent(command.name(), command) != null) {
                throw new IllegalStateException("Duplicated command " + command.name());
            }
        }
    }

    @Override
    public CommandDeclaration<?> command(String name, SessionPlayer player) {
        CommandDeclaration<?> command = commands.get(name);
        if (command == null) {
            throw BffError.UNKNOWN_COMMAND.problem().with("command", name);
        }
        if (command.adminOnly() && !player.admin()) {
            throw BffError.COMMAND_FORBIDDEN.problem().with("command", name);
        }
        return command;
    }

    @Override
    public <B> CompletableFuture<CommandResult> send(CommandDeclaration<B> command, SessionPlayer player, @Nullable B body) {
        try {
            return command.command(player, body).toCompletableFuture()
                    .thenCompose(prepared -> bus.send(command.name(), prepared))
                    .thenCompose(result -> command.after(player)
                            .thenApply(_ -> new CommandResult(createdId(result))));
        } catch (BffProblem problem) {
            return CompletableFuture.failedFuture(problem);
        }
    }

    /**
     * Id de l'agrégat créé : le service le renvoie typé ({@link Identifier}, dont {@code toString} est la valeur) ;
     * {@code null} quand la commande ne crée rien.
     */
    private static String createdId(Object result) {
        if (result instanceof Identifier || result instanceof String) {
            return result.toString();
        }
        return null;
    }
}
