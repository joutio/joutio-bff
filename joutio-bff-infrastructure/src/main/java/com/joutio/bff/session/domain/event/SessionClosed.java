package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.Objects;
import java.util.Set;

/**
 * Une session STOMP s'est fermée : les canaux qu'elle tenait sont libérés. Ce que cette fermeture change pour la
 * présence du joueur ou d'une salle est une conséquence calculée par l'application.
 */
public record SessionClosed(PlayerIdentifier playerId,
                            SessionIdentifier sessionId,
                            Set<SessionChannel> closedChannels) implements DomainEvent {

    public SessionClosed {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(sessionId, "sessionId");
        closedChannels = Set.copyOf(Objects.requireNonNull(closedChannels, "closedChannels"));
    }
}
