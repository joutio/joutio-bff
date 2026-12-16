package com.joutio.bff.session.infrastructure.out.persistence.mapper;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.ChannelSubscription;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionJpaEntity;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** La session devient une ligne et ses canaux, puis redevient la même session. */
class SessionJpaEntityMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final ChannelSubscription ROOM = new ChannelSubscription(
            new SubscriptionIdentifier("sub-1"),
            new PresenceChannel("/topic/rooms/r1/presence"));

    @Test
    void the_entity_holds_every_field() {
        SessionJpaEntity entity = SessionJpaEntityMapper.toEntity(session());

        assertThat(entity.getSessionId()).isEqualTo("s1");
        assertThat(entity.getPlayerId()).isEqualTo("u1");
        assertThat(entity.getPod()).isEqualTo("joutio-bff:pod-1");
        assertThat(entity.getRenewedAt()).isEqualTo(NOW);
        assertThat(entity.getChannels()).isEqualTo(Map.of("sub-1", "/topic/rooms/r1/presence"));
    }

    @Test
    void the_session_is_restored_from_its_entity() {
        Session restored = SessionJpaEntityMapper.toAggregate(SessionJpaEntityMapper.toEntity(session()));

        assertThat(restored.getId()).isEqualTo(new SessionIdentifier("s1"));
        assertThat(restored.playerId()).isEqualTo(new PlayerIdentifier("u1"));
        assertThat(restored.pod()).isEqualTo(new SessionInstance("joutio-bff:pod-1"));
        assertThat(restored.renewedAt()).isEqualTo(NOW);
        assertThat(restored.subscriptions()).containsExactly(ROOM);
    }

    private static Session session() {
        return Session.restore(
                new SessionIdentifier("s1"),
                new PlayerIdentifier("u1"),
                new SessionInstance("joutio-bff:pod-1"),
                NOW,
                List.of(ROOM));
    }
}
