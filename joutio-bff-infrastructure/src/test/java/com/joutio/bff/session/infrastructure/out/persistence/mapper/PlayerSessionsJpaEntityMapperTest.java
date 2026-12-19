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
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** L'agrégat et ses lignes : version de la racine, instance, déconnexion et abonnements de chaque session. */
class PlayerSessionsJpaEntityMapperTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final SessionSubscription ROOM = new SessionSubscription(
            new SubscriptionIdentifier("sub-1"), new SessionChannel("/topic/rooms/r1/presence"));

    @Test
    void a_session_is_written_with_all_its_fields_and_read_back() {
        SessionEntity session = new SessionEntity(new SessionIdentifier("s1"), new HostIdentifier("joutio-bff:pod-1"),
                List.of(ROOM), NOW);

        PlayerSessionJpaEntity entity = PlayerSessionsJpaEntityMapper.toEntity(PLAYER, session);

        assertThat(entity.getSessionId()).isEqualTo("s1");
        assertThat(entity.getPlayerId()).isEqualTo("u1");
        assertThat(entity.getHost()).isEqualTo("joutio-bff:pod-1");
        assertThat(entity.getDisconnectedAt()).isEqualTo(NOW);
        assertThat(entity.getSubscriptions())
                .containsExactly(new SessionSubscriptionJpaEmbeddable("sub-1", "/topic/rooms/r1/presence"));

        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW);
        root.setVersion(3);
        PlayerSessions aggregate = PlayerSessionsJpaEntityMapper.toAggregate(root, List.of(entity));

        assertThat(aggregate.version()).contains(3L);
        SessionEntity read = aggregate.sessions().getFirst();
        assertThat(read.host()).isEqualTo(session.host());
        assertThat(read.disconnectedAt()).contains(NOW);
        assertThat(read.subscriptions()).containsExactly(ROOM);
    }

    @Test
    void applying_a_session_replaces_its_disconnection_and_subscriptions() {
        PlayerSessionJpaEntity entity = new PlayerSessionJpaEntity("s1", "u1", "joutio-bff:pod-1", NOW,
                Set.of(new SessionSubscriptionJpaEmbeddable("old", "/topic/rooms/r0/presence")));
        SessionEntity session = new SessionEntity(new SessionIdentifier("s1"), new HostIdentifier("joutio-bff:pod-1"),
                List.of(ROOM), null);

        PlayerSessionsJpaEntityMapper.apply(session, entity);

        assertThat(entity.getDisconnectedAt()).isNull();
        assertThat(entity.getSubscriptions())
                .containsExactly(new SessionSubscriptionJpaEmbeddable("sub-1", "/topic/rooms/r1/presence"));
    }
}
