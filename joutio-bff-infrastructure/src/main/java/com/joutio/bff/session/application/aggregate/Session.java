package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.ChannelSubscription;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Une connexion STOMP d'un joueur, tenue par un pod, avec les canaux de présence (écrans) qu'elle a ouverts. */
public final class Session implements AggregateRoot<Session, SessionIdentifier> {

    private final SessionIdentifier id;
    private final PlayerIdentifier playerId;
    private final SessionInstance pod;
    private final Instant renewedAt;
    private final List<ChannelSubscription> subscriptions;

    private Session(SessionIdentifier id,
                    PlayerIdentifier playerId,
                    SessionInstance pod,
                    Instant renewedAt,
                    List<ChannelSubscription> subscriptions) {
        this.id = id;
        this.playerId = playerId;
        this.pod = pod;
        this.renewedAt = renewedAt;
        this.subscriptions = new ArrayList<>(subscriptions);
    }

    /** La connexion s'ouvre, sans canal. */
    public static Session open(SessionIdentifier id, PlayerIdentifier playerId, SessionInstance pod, Instant now) {
        return new Session(id, playerId, pod, now, List.of());
    }

    /** La session telle qu'enregistrée. */
    public static Session restore(SessionIdentifier id,
                                  PlayerIdentifier playerId,
                                  SessionInstance pod,
                                  Instant renewedAt,
                                  List<ChannelSubscription> subscriptions) {
        return new Session(id, playerId, pod, renewedAt, subscriptions);
    }

    /** L'abonnement ouvre un canal de présence. */
    public void subscribe(SubscriptionIdentifier subscriptionId, PresenceChannel channel) {
        subscriptions.add(new ChannelSubscription(subscriptionId, channel));
    }

    /** L'abonnement se ferme : le canal qu'il avait ouvert, vide pour un abonnement qui n'était pas de présence. */
    public Optional<PresenceChannel> unsubscribe(SubscriptionIdentifier subscriptionId) {
        Optional<ChannelSubscription> closed = subscriptions.stream()
                .filter(subscription -> subscription.subscriptionId().equals(subscriptionId))
                .findFirst();
        closed.ifPresent(subscriptions::remove);
        return closed.map(ChannelSubscription::channel);
    }

    /** Les canaux ouverts, chacun une fois. */
    public List<PresenceChannel> channels() {
        return subscriptions.stream()
                .map(ChannelSubscription::channel)
                .distinct()
                .toList();
    }

    @Override
    public SessionIdentifier getId() {
        return id;
    }

    public PlayerIdentifier playerId() {
        return playerId;
    }

    public SessionInstance pod() {
        return pod;
    }

    public Instant renewedAt() {
        return renewedAt;
    }

    public List<ChannelSubscription> subscriptions() {
        return List.copyOf(subscriptions);
    }
}
