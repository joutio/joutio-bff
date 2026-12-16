package com.joutio.bff.session.infrastructure.out.persistence.mapper;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionChannelJpaEmbeddable;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Seule classe qui connaît à la fois l'agrégat {@link PlayerSessions} et ses entités JPA. */
public final class PlayerSessionsJpaEntityMapper {

    private static final String ROOM = "ROOM";
    private static final String MATCHMAKING = "MATCHMAKING";

    private PlayerSessionsJpaEntityMapper() {
    }

    /** L'agrégat tel qu'enregistré : les sessions du joueur et leurs canaux typés. */
    public static PlayerSessions toAggregate(String playerId, List<PlayerSessionJpaEntity> entities) {
        List<SessionEntity> sessions = entities.stream()
                .map(PlayerSessionsJpaEntityMapper::toSession)
                .toList();
        return PlayerSessions.restore(new PlayerIdentifier(playerId), sessions);
    }

    /** Remplit les canaux d'une entité de session depuis l'entité de domaine. */
    public static void applyChannels(SessionEntity session, PlayerSessionJpaEntity entity) {
        Set<SessionChannelJpaEmbeddable> channels = session.channels().stream()
                .map(PlayerSessionsJpaEntityMapper::toEmbeddable)
                .collect(Collectors.toSet());
        entity.getChannels().clear();
        entity.getChannels().addAll(channels);
    }

    /** Une nouvelle entité JPA de session, tous ses champs remplis. */
    public static PlayerSessionJpaEntity toEntity(PlayerIdentifier playerId, SessionEntity session) {
        Set<SessionChannelJpaEmbeddable> channels = session.channels().stream()
                .map(PlayerSessionsJpaEntityMapper::toEmbeddable)
                .collect(Collectors.toSet());
        return new PlayerSessionJpaEntity(session.getId().value(), playerId.value(), channels);
    }

    private static SessionEntity toSession(PlayerSessionJpaEntity entity) {
        Set<SessionChannel> channels = entity.getChannels().stream()
                .map(PlayerSessionsJpaEntityMapper::toChannel)
                .collect(Collectors.toSet());
        return new SessionEntity(new SessionIdentifier(entity.getSessionId()), channels);
    }

    private static SessionChannelJpaEmbeddable toEmbeddable(SessionChannel channel) {
        return switch (channel) {
            case RoomChannel room -> new SessionChannelJpaEmbeddable(ROOM, room.roomId().value());
            case MatchmakingChannel ticket ->
                    new SessionChannelJpaEmbeddable(MATCHMAKING, ticket.ticketId().value());
        };
    }

    private static SessionChannel toChannel(SessionChannelJpaEmbeddable embeddable) {
        return switch (embeddable.getChannelType()) {
            case ROOM -> new RoomChannel(new RoomIdentifier(embeddable.getResourceId()));
            case MATCHMAKING -> new MatchmakingChannel(new MatchmakingIdentifier(embeddable.getResourceId()));
            default -> throw new IllegalStateException("Unknown session channel type " + embeddable.getChannelType());
        };
    }
}
