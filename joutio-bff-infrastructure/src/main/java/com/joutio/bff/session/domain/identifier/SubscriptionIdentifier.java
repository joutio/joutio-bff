package com.joutio.bff.session.domain.identifier;

import org.jmolecules.ddd.types.Identifier;

import java.util.Objects;

/** Identifiant d'un abonnement STOMP, attribué par le client, unique dans sa session. */
public record SubscriptionIdentifier(String value) implements Identifier {

    public SubscriptionIdentifier {
        Objects.requireNonNull(value, "value");
    }
}
