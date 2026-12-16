package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/**
 * Une session du joueur a ouvert un canal de présence.
 *
 * @param firstForPlayer aucune autre session du joueur n'avait ce canal ouvert
 */
public record ChannelSubscribed(PlayerIdentifier playerId,
                                PresenceChannel channel,
                                boolean firstForPlayer) implements DomainEvent {
}
