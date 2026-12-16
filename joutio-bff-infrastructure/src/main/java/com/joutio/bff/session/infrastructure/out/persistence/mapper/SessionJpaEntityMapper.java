package com.joutio.bff.session.infrastructure.out.persistence.mapper;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.ChannelSubscription;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionJpaEntity;
import com.joutio.player.domain.identifier.PlayerIdentifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Seule classe qui connaît à la fois la session et son entité ; {@code toEntity} remplit tous les champs. */
public final class SessionJpaEntityMapper {

    private SessionJpaEntityMapper() {
    }

    public static SessionJpaEntity toEntity(Session session) {
        Map<String, String> channels = new HashMap<>();
        for (ChannelSubscription subscription : session.subscriptions()) {
            channels.put(subscription.subscriptionId().value(), subscription.channel().destination());
        }
        SessionJpaEntity entity = new SessionJpaEntity();
        entity.setSessionId(session.getId().value());
        entity.setPlayerId(session.playerId().value());
        entity.setPod(session.pod().value());
        entity.setRenewedAt(session.renewedAt());
        entity.setChannels(channels);
        return entity;
    }

    public static Session toAggregate(SessionJpaEntity entity) {
        List<ChannelSubscription> subscriptions = entity.getChannels().entrySet().stream()
                .map(channel -> new ChannelSubscription(
                        new SubscriptionIdentifier(channel.getKey()),
                        new PresenceChannel(channel.getValue())))
                .toList();
        return Session.restore(
                new SessionIdentifier(entity.getSessionId()),
                new PlayerIdentifier(entity.getPlayerId()),
                new SessionInstance(entity.getPod()),
                entity.getRenewedAt(),
                subscriptions);
    }
}
