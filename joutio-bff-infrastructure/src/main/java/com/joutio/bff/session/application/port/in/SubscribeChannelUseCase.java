package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.PresenceChannel;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir un canal de présence dans une session (écran affiché). */
@PrimaryPort
public interface SubscribeChannelUseCase {

    /** Compte le canal dans la session et publie {@code ChannelSubscribed}. */
    void subscribe(SessionIdentifier sessionId, SubscriptionIdentifier subscriptionId, PresenceChannel channel);
}
