package com.joutio.bff.session.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Ce que le jeton dit du joueur connecté : son compte, et s'il a le rôle {@code ROLE_ADMIN}. */
public record SessionCredentials(UserIdentifier userId, boolean admin) implements ValueObject {

    public SessionCredentials {
        Objects.requireNonNull(userId, "userId");
    }

    /** Un joueur sans rôle : le jeton d'une session STOMP ne porte que son identité. */
    public static SessionCredentials player(UserIdentifier userId) {
        return new SessionCredentials(userId, false);
    }
}
