package com.joutio.bff.session.application.entity;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionSubscription;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Une connexion STOMP d'un joueur, entité interne de l'agrégat {@link PlayerSessions} : son identité est l'identifiant
 * attribué par le broker ; elle est portée par une instance du BFF, tient ses abonnements aux canaux de présence et,
 * une fois sa connexion perdue, l'instant de sa déconnexion. Elle ne change que par les événements de sa racine.
 */
public final class SessionEntity implements Entity<PlayerSessions, SessionIdentifier> {

    private final SessionIdentifier id;
    private final HostIdentifier host;
    private final List<SessionSubscription> subscriptions;
    private @Nullable Instant disconnectedAt;

    /** Une session telle qu'enregistrée ; {@code disconnectedAt} absent tant qu'elle est connectée. */
    public SessionEntity(SessionIdentifier id,
                         HostIdentifier host,
                         List<SessionSubscription> subscriptions,
                         @Nullable Instant disconnectedAt) {
        this.id = id;
        this.host = host;
        this.subscriptions = new ArrayList<>(subscriptions);
        this.disconnectedAt = disconnectedAt;
    }

    /** Une session qui vient de s'ouvrir : connectée, sans abonnement. */
    public static SessionEntity opened(SessionIdentifier id, HostIdentifier host) {
        return new SessionEntity(id, host, List.of(), null);
    }

    @Override
    public SessionIdentifier getId() {
        return id;
    }

    public HostIdentifier host() {
        return host;
    }

    /** Ses abonnements, en lecture seule. */
    public List<SessionSubscription> subscriptions() {
        return List.copyOf(subscriptions);
    }

    /** L'instant où sa connexion a été perdue, absent tant qu'elle est connectée. */
    public Optional<Instant> disconnectedAt() {
        return Optional.ofNullable(disconnectedAt);
    }

    public boolean isDisconnected() {
        return disconnectedAt != null;
    }

    /** Cet abonnement est-il déjà connu de la session ? */
    public boolean holds(SubscriptionIdentifier subscriptionId) {
        return channelOf(subscriptionId).isPresent();
    }

    /** Le canal de cet abonnement, absent s'il n'est pas connu de la session. */
    public Optional<SessionChannel> channelOf(SubscriptionIdentifier subscriptionId) {
        return subscriptions.stream()
                .filter(subscription -> subscription.subscriptionId().equals(subscriptionId))
                .map(SessionSubscription::channel)
                .findFirst();
    }

    /** Le nombre d'abonnements de la session à ce canal. */
    public long subscriptionsTo(SessionChannel channel) {
        return subscriptions.stream().filter(subscription -> subscription.channel().equals(channel)).count();
    }

    /** Les canaux qu'elle tient. */
    public Set<SessionChannel> channels() {
        return subscriptions.stream().map(SessionSubscription::channel).collect(Collectors.toUnmodifiableSet());
    }

    /** Mutation de {@code ChannelSubscribedEvent}. */
    public void subscribe(SubscriptionIdentifier subscriptionId, SessionChannel channel) {
        subscriptions.add(new SessionSubscription(subscriptionId, channel));
    }

    /** Mutation de {@code ChannelUnsubscribedEvent}. */
    public void unsubscribe(SubscriptionIdentifier subscriptionId) {
        subscriptions.removeIf(subscription -> subscription.subscriptionId().equals(subscriptionId));
    }

    /** Mutation de {@code SessionDisconnectedEvent}. */
    public void disconnect(Instant at) {
        disconnectedAt = at;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof SessionEntity session && id.equals(session.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
