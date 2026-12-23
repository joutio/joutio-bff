package com.joutio.bff.session.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'un abonnement STOMP dans sa session, attribué par le client. Jamais nul ni vide. */
public record SubscriptionIdentifier(String value) implements Identifier {

    public SubscriptionIdentifier {
        IdentifierProblems.requireValue(value, SubscriptionIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
