package com.joutio.bff.session.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Une session du joueur tient-elle ce canal de présence ? */
public record CheckChannelSubscriptionQuery(PlayerIdentifier playerId, SessionChannel channel) implements ValueObject {
}
