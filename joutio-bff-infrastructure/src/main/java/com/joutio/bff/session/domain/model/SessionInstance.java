package com.joutio.bff.session.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Le pod qui tient des sessions ({@code application:hostname}) : il les renouvelle, et les ferme à l'arrêt. */
public record SessionInstance(String value) implements ValueObject {

    public SessionInstance {
        Objects.requireNonNull(value, "value");
    }

    public static SessionInstance of(String applicationName, String hostname) {
        return new SessionInstance(applicationName + ":" + hostname);
    }
}
