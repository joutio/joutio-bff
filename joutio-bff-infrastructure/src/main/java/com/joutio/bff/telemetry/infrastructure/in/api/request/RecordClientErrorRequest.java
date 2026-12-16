package com.joutio.bff.telemetry.infrastructure.in.api.request;

import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Erreur côté navigateur (exception JS, promesse rejetée, erreur de rendu React).
 * Le client n'envoie ni identité, ni contenu de formulaire : uniquement le diagnostic technique.
 */
public record RecordClientErrorRequest(
        @NotBlank @Size(max = 40) String type,
        @NotBlank @Size(max = 500) String message,
        @Size(max = 4000) String stack,
        @Size(max = 120) String route,
        @Size(max = 64) String buildId,
        @Size(max = 120) String source
) {

    public RecordClientErrorCommand toCommand(UserIdentifier player) {
        ClientErrorReport report = new ClientErrorReport(type, message, stack, route, buildId, source);
        return new RecordClientErrorCommand(player, report);
    }
}
