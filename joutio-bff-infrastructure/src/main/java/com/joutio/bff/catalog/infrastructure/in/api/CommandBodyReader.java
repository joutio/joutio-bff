package com.joutio.bff.catalog.infrastructure.in.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/** Lit le corps JSON d'une commande du catalogue dans son record et le valide (Bean Validation). */
@Component
@PrimaryAdapter
public class CommandBodyReader {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public CommandBodyReader(ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    /** Le corps lu et validé, {@code null} pour une commande sans corps ; {@code INVALID_COMMAND_BODY} sinon. */
    public <B> @Nullable B read(CommandDeclaration<B> command, @Nullable JsonNode body) {
        if (!command.hasBody()) {
            return null;
        }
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
            String detail = violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            throw BffError.INVALID_COMMAND_BODY.problem(detail).with("command", command.name());
        }
        return value;
    }
}
