package com.joutio.bff.session.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;

/** Identifiant d'un abonnement STOMP dans sa session, attribué par le client. Jamais nul ni vide. */
public record SubscriptionIdentifier(String value) implements Identifier {

    public SubscriptionIdentifier {
        IdentifierProblems.requireValue(value, SubscriptionIdentifier.class);
    }

    @Override
    public String toString() {
        return value;
    }
}
