package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.List;

/**
 * Une session du joueur s'est fermée (après la grâce de déconnexion, ou pod mort).
 *
 * @param leftChannels les canaux de la session qu'aucune autre session du joueur n'a ouverts
 */
public record SessionClosed(PlayerIdentifier playerId, List<PresenceChannel> leftChannels) implements DomainEvent {

    public SessionClosed {
        leftChannels = List.copyOf(leftChannels);
    }
}
