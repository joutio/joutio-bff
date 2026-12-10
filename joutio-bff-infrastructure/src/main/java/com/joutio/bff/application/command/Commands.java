package com.joutio.bff.application.command;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.types.Identifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** Catalogue des commandes du BFF : lit le corps, le valide, et envoie la commande au service propriétaire. */
@Service
public class Commands {

    private final Map<String, Command<?>> commands = new HashMap<>();
    private final CommandGateway commandGateway;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final MeterRegistry meters;

    @Autowired
    public Commands(ObjectProvider<Command<?>> commands, CommandGateway commandGateway, ObjectMapper objectMapper,
                    Validator validator, MeterRegistry meters) {
        this(commands.orderedStream().toList(), commandGateway, objectMapper, validator, meters);
    }

    public Commands(List<Command<?>> commands, CommandGateway commandGateway, ObjectMapper objectMapper,
                    Validator validator, MeterRegistry meters) {
        this.commandGateway = commandGateway;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.meters = meters;
        for (Command<?> command : commands) {
            if (this.commands.putIfAbsent(command.name(), command) != null) {
                throw new IllegalStateException("Duplicated command " + command.name());
            }
        }
    }

    public CompletableFuture<CommandResult> send(String name, Caller caller, JsonNode body) {
        Command<?> command = commands.get(name);
        if (command == null) {
            return CompletableFuture.failedFuture(BffError.UNKNOWN_COMMAND.problem().with("command", name));
        }
        if (command.adminOnly() && !caller.admin()) {
            return CompletableFuture.failedFuture(BffError.COMMAND_FORBIDDEN.problem().with("command", name));
        }
        try {
            return send(command, caller, body);
        } catch (BffProblem problem) {
            return CompletableFuture.failedFuture(problem);
        }
    }

    private <B> CompletableFuture<CommandResult> send(Command<B> command, Caller caller, JsonNode body) {
        B value = command.hasBody() ? body(command, body) : null;
        return command.command(caller, value).toCompletableFuture()
                .thenCompose(commandGateway::send)
                .whenComplete((_, error) -> {
                    String type = refusal(error);
                    if (type != null) {
                        meters.counter("joutio.commands.refused", "command", command.name(), "type", type).increment();
                    }
                })
                .thenCompose(result -> command.after(caller)
                        .thenApply(_ -> new CommandResult(createdId(result))));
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

    /**
     * Type RFC 7807 d'un refus du service propriétaire ({@code CommandExecutionException.details.type}), compté par
     * {@code joutio.commands.refused} (réponses tardives d'un duel, par exemple) ; {@code null} sinon.
     */
    private static String refusal(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof CommandExecutionException execution) {
                return execution.getDetails()
                        .filter(Map.class::isInstance)
                        .map(details -> ((Map<?, ?>) details).get("type"))
                        .map(String::valueOf)
                        .orElse(null);
            }
        }
        return null;
    }

    private <B> B body(Command<B> command, JsonNode body) {
        if (body == null || body.isNull() || body.isMissingNode()) {
            throw BffError.INVALID_COMMAND_BODY.problem("A body is required").with("command", command.name());
        }
        B value;
        try {
            value = objectMapper.treeToValue(body, command.bodyType());
        } catch (JsonProcessingException | IllegalArgumentException unreadable) {
            throw BffError.INVALID_COMMAND_BODY.problem("The body is not readable").with("command", command.name());
        }
        Set<ConstraintViolation<B>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            throw BffError.INVALID_COMMAND_BODY.problem(violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "))).with("command", command.name());
        }
        return value;
    }
}
