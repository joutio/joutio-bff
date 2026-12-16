package com.joutio.bff.session.domain.model;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** La session d'un joueur, désignée par sa propriété technique (maintenance d'un pod expiré ou d'une incarnation). */
public record SessionReference(PlayerIdentifier playerId, SessionIdentifier sessionId) implements ValueObject {

    public SessionReference {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
    }
}
