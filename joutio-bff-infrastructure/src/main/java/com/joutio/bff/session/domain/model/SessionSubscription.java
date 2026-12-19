package com.joutio.bff.session.domain.model;

import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Un abonnement STOMP d'une session à un canal de présence. */
public record SessionSubscription(SubscriptionIdentifier subscriptionId, SessionChannel channel) implements ValueObject {
}
