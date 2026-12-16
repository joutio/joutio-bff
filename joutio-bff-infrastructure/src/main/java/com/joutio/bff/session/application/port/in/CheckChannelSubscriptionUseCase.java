package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Savoir si un joueur a encore un écran ouvert : une de ses sessions est abonnée au canal de présence. */
@PrimaryPort
public interface CheckChannelSubscriptionUseCase {

    boolean isSubscribed(PlayerIdentifier playerId, PresenceChannel channel);
}
