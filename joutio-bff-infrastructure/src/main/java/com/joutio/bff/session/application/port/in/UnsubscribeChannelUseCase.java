package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer un abonnement d'une session (écran quitté). */
@PrimaryPort
public interface UnsubscribeChannelUseCase {

    /** Retire le canal de présence de cet abonnement et publie {@code ChannelUnsubscribed} ; un autre abonnement est ignoré. */
    void unsubscribe(SessionIdentifier sessionId, SubscriptionIdentifier subscriptionId);
}
