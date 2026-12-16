package com.joutio.bff.telemetry.infrastructure.in.api.request;

import com.joutio.bff.telemetry.domain.command.RecordProductEventCommand;
import com.joutio.bff.telemetry.domain.model.ProductEventName;
import com.joutio.bff.telemetry.domain.model.ProductEventProperties;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Événement produit émis par le client web (activation, choix de mode de jeu…).
 *
 * <p>Le nom est volontairement une chaîne : le service applique une allowlist stricte, et
 * les propriétés sont limitées à quelques clés bornées (pas de PII, pas de cardinalité libre).</p>
 */
public record RecordProductEventRequest(
        @NotBlank @Size(max = 64) String name,
        @Size(max = 8) Map<String, @Size(max = 64) String> properties
) {

    public RecordProductEventCommand toCommand(UserIdentifier player) {
        return new RecordProductEventCommand(
                player,
                new ProductEventName(name),
                new ProductEventProperties(properties));
    }
}
