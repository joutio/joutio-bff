package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/**
 * Une session du joueur a fermé un canal de présence (écran quitté).
 *
 * @param lastForPlayer plus aucune session du joueur n'a ce canal ouvert
 */
public record ChannelUnsubscribed(PlayerIdentifier playerId,
                                  PresenceChannel channel,
                                  boolean lastForPlayer) implements DomainEvent {
}
