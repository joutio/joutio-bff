package com.joutio.bff.telemetry.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Nom d'un événement produit tel que le client l'envoie ; seuls ceux de {@link TelemetryRules#EVENTS} sont comptés. */
public record ProductEventName(String value) implements ValueObject {

    public ProductEventName {
        if (value == null || value.isBlank()) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("name is required");
        }
    }

    public boolean known() {
        return TelemetryRules.EVENTS.contains(value);
    }
}
