package com.joutio.bff.catalog.infrastructure.in.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.application.port.in.SendCommandUseCase;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.session.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/commands} — une commande du catalogue, au nom du joueur connecté ({@link SessionPlayer}, résolu par le
 * contexte session) ; répond {@code { id }}. Le corps est lu et validé ici ({@link CommandBodyReader}) avant le cas
 * d'usage. Une commande {@link CommandDeclaration#admin() admin} exige {@code ROLE_ADMIN}.
 */
@RestController
@RequestMapping("/api/commands")
@PrimaryAdapter
public class CommandController {

    private final SendCommandUseCase commands;
    private final CommandBodyReader bodies;

    public CommandController(SendCommandUseCase commands, CommandBodyReader bodies) {
        this.commands = commands;
        this.bodies = bodies;
    }

    @PostMapping("/{command}")
    public CompletableFuture<CommandResult> send(@PathVariable String command,
                                                 @RequestBody(required = false) JsonNode body,
                                                 SessionPlayer player) {
        CommandDeclaration<?> declaration = commands.command(command, player);
        return send(declaration, player, body);
    }

    private <B> CompletableFuture<CommandResult> send(CommandDeclaration<B> declaration,
                                                      SessionPlayer player,
                                                      @Nullable JsonNode body) {
        B value = bodies.read(declaration, body);
        return commands.send(declaration, player, value);
    }
}
