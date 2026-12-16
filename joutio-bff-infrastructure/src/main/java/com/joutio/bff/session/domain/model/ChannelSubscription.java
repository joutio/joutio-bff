package com.joutio.bff.session.domain.model;

import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Un canal de présence ouvert par une session, sous l'abonnement STOMP qui l'a ouvert. */
public record ChannelSubscription(SubscriptionIdentifier subscriptionId, PresenceChannel channel) implements ValueObject {

    public ChannelSubscription {
        Objects.requireNonNull(subscriptionId, "subscriptionId");
        Objects.requireNonNull(channel, "channel");
    }
}
