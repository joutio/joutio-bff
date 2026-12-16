package com.joutio.bff.presence.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Le pod qui tient des sessions ({@code application:hostname}) : il les renouvelle, et les ferme à l'arrêt. */
public record PresenceInstance(String value) implements ValueObject {

    public PresenceInstance {
        Objects.requireNonNull(value, "value");
    }

    public static PresenceInstance of(String applicationName, String hostname) {
        return new PresenceInstance(applicationName + ":" + hostname);
    }
}
