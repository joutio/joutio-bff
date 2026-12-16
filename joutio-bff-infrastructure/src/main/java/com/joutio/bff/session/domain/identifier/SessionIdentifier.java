package com.joutio.bff.session.domain.identifier;

import org.jmolecules.ddd.types.Identifier;

import java.util.Objects;

/** Identifiant d'une session STOMP, attribué par le broker à la connexion. */
public record SessionIdentifier(String value) implements Identifier {

    public SessionIdentifier {
        Objects.requireNonNull(value, "value");
    }
}
