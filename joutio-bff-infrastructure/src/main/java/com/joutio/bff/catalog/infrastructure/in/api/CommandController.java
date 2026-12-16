package com.joutio.bff.catalog.infrastructure.in.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.port.in.SendCommandUseCase;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.bff.shared.infrastructure.config.AdminRole;
import com.joutio.microservice.security.SecurityHelper;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/commands} — une commande du catalogue, au nom du joueur connecté ; répond {@code { id }}. Le corps est lu
 * et validé ici ({@link CommandBodyReader}) avant le cas d'usage. Une commande
 * {@link com.joutio.bff.catalog.domain.declaration.Command#admin() admin} exige {@code ROLE_ADMIN}.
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
                                                 @RequestBody(required = false) JsonNode body) {
        Caller caller = new Caller(SecurityHelper.getUserId(),
                AdminRole.isAdmin(SecurityContextHolder.getContext().getAuthentication()));
        CommandDeclaration<?> declaration = commands.command(command, caller);
        return send(declaration, caller, body);
    }

    private <B> CompletableFuture<CommandResult> send(CommandDeclaration<B> declaration, Caller caller, @Nullable JsonNode body) {
        B value = bodies.read(declaration, body);
        return commands.send(declaration, caller, value);
    }
}
