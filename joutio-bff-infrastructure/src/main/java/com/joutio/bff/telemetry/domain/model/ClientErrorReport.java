package com.joutio.bff.telemetry.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Diagnostic d'une erreur du navigateur (exception JS, promesse rejetée, rendu React, appel d'API) : jamais d'identité
 * ni de contenu de formulaire.
 */
public record ClientErrorReport(
        String type,
        String message,
        @Nullable String stack,
        @Nullable String route,
        @Nullable String buildId,
        @Nullable String source) implements ValueObject {

    public ClientErrorReport {
        if (type == null || type.isBlank()) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("type is required");
        }
        if (message == null || message.isBlank()) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("message is required");
        }
    }

    /** Le diagnostic prêt à journaliser : type connu ou {@code UNKNOWN}, route normalisée, textes sur une ligne et tronqués. */
    public ClientErrorReport sanitized() {
        return new ClientErrorReport(
                TelemetryRules.errorType(type),
                TelemetryRules.truncate(message, TelemetryRules.MAX_MESSAGE_LENGTH),
                TelemetryRules.truncate(stack, TelemetryRules.MAX_STACK_LENGTH),
                TelemetryRules.normalizeRoute(route),
                TelemetryRules.truncate(buildId, TelemetryRules.MAX_BUILD_ID_LENGTH),
                TelemetryRules.truncate(source, TelemetryRules.MAX_SOURCE_LENGTH));
    }
}
