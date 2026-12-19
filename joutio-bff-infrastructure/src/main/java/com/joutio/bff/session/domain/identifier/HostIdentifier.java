package com.joutio.bff.session.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;

/** Identifiant d'une instance du BFF qui porte des connexions STOMP. Jamais nul ni vide. */
public record HostIdentifier(String value) implements Identifier {

    public HostIdentifier {
        IdentifierProblems.requireValue(value, HostIdentifier.class);
    }

    @Override
    public String toString() {
        return value;
    }
}
