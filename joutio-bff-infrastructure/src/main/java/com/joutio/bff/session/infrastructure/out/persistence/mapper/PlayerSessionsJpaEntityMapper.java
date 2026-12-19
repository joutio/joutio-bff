package com.joutio.bff.session.infrastructure.out.persistence.mapper;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionSubscription;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionSubscriptionJpaEmbeddable;
import com.joutio.player.domain.identifier.PlayerIdentifier;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Seule classe qui connaît à la fois l'agrégat {@link PlayerSessions} et ses entités JPA. */
public final class PlayerSessionsJpaEntityMapper {

    private PlayerSessionsJpaEntityMapper() {
    }

    /** L'agrégat tel qu'enregistré : la version de sa racine, ses sessions et leurs abonnements. */
    public static PlayerSessions toAggregate(PlayerSessionsJpaEntity root, List<PlayerSessionJpaEntity> entities) {
        List<SessionEntity> sessions = entities.stream()
                .map(PlayerSessionsJpaEntityMapper::toSession)
                .toList();
        return PlayerSessions.restore(new PlayerIdentifier(root.getPlayerId()), root.getVersion(), sessions);
    }

    /** Une nouvelle entité JPA de session, tous ses champs remplis. */
    public static PlayerSessionJpaEntity toEntity(PlayerIdentifier playerId, SessionEntity session) {
        return new PlayerSessionJpaEntity(
                session.getId().value(),
                playerId.value(),
                session.host().value(),
                session.disconnectedAt().orElse(null),
                toEmbeddables(session));
    }

    /** Reporte sur une entité JPA de session ce qui peut changer : déconnexion et abonnements. */
    public static void apply(SessionEntity session, PlayerSessionJpaEntity entity) {
        entity.setDisconnectedAt(session.disconnectedAt().orElse(null));
        entity.getSubscriptions().clear();
        entity.getSubscriptions().addAll(toEmbeddables(session));
    }

    private static SessionEntity toSession(PlayerSessionJpaEntity entity) {
        List<SessionSubscription> subscriptions = entity.getSubscriptions().stream()
                .map(embeddable -> new SessionSubscription(
                        new SubscriptionIdentifier(embeddable.getSubscriptionId()),
                        new SessionChannel(embeddable.getChannel())))
                .toList();
        return new SessionEntity(
                new SessionIdentifier(entity.getSessionId()),
                new HostIdentifier(entity.getHost()),
                subscriptions,
                entity.getDisconnectedAt());
    }

    private static Set<SessionSubscriptionJpaEmbeddable> toEmbeddables(SessionEntity session) {
        return session.subscriptions().stream()
                .map(subscription -> new SessionSubscriptionJpaEmbeddable(
                        subscription.subscriptionId().value(),
                        subscription.channel().value()))
                .collect(Collectors.toSet());
    }
}
