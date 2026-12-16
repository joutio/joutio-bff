package com.joutio.bff.presence.domain.identifier;

import org.jmolecules.ddd.types.Identifier;

import java.util.Objects;

/** Identifiant d'une session STOMP de présence, attribué par le broker à la connexion. */
public record PresenceSessionIdentifier(String value) implements Identifier {

    public PresenceSessionIdentifier {
        Objects.requireNonNull(value, "value");
    }
}
