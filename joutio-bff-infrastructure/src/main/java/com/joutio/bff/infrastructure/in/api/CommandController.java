package com.joutio.bff.infrastructure.in.api;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.infrastructure.config.AdminRole;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.command.CommandResult;
import com.joutio.bff.application.command.Commands;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/commands} — une commande du catalogue, au nom du joueur connecté ; répond {@code { version }}. Une commande
 * {@link com.joutio.bff.application.command.Command#admin() admin} exige {@code ROLE_ADMIN}.
 */
@RestController
@RequestMapping("/api/commands")
@PrimaryAdapter
public class CommandController {

    private final Commands commands;

    public CommandController(Commands commands) {
        this.commands = commands;
    }

    @PostMapping("/{command}")
    public CompletableFuture<CommandResult> send(@PathVariable String command,
                                                 @RequestBody(required = false) JsonNode body) {
        Caller caller = new Caller(SecurityHelper.getUserId(),
                AdminRole.isAdmin(SecurityContextHolder.getContext().getAuthentication()));
        return commands.send(command, caller, body);
    }
}
