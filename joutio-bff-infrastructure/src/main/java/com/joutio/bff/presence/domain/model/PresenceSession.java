package com.joutio.bff.presence.domain.model;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Une session STOMP comptée dans une portée : une session compte une fois pour la connexion, une fois par salon. */
public record PresenceSession(PresenceSessionIdentifier sessionId, PresenceScope scope) implements ValueObject {

    public PresenceSession {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(scope, "scope");
    }
}
