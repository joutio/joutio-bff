package com.joutio.bff.session.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une session STOMP, attribué par le broker à la connexion. Jamais nul ni vide. */
public record SessionIdentifier(String value) implements Identifier {

    public SessionIdentifier {
        IdentifierProblems.requireValue(value, SessionIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
