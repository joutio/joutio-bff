package com.joutio.bff.session.infrastructure.out.persistence.mapper;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Les canaux typés et les sessions sont relus et écrits sans perdre leur nature. */
class PlayerSessionsJpaEntityMapperTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));
    private static final SessionChannel TICKET = new MatchmakingChannel(new MatchmakingIdentifier("k1"));

    @Test
    void a_session_and_its_typed_channels_are_written_then_restored() {
        SessionEntity session = new SessionEntity(S1, Set.of(ROOM, TICKET));

        PlayerSessionJpaEntity entity = PlayerSessionsJpaEntityMapper.toEntity(PLAYER, session);
        PlayerSessions restored = PlayerSessionsJpaEntityMapper.toAggregate("u1", List.of(entity));

        assertThat(entity.getSessionId()).isEqualTo("s1");
        assertThat(entity.getPlayerId()).isEqualTo("u1");
        assertThat(entity.getChannels()).hasSize(2);
        assertThat(restored.getId()).isEqualTo(PLAYER);
        assertThat(restored.sessions()).hasSize(1);
        assertThat(restored.holds(ROOM)).isTrue();
        assertThat(restored.holds(TICKET)).isTrue();
    }

    @Test
    void applying_channels_replaces_the_entities_channels() {
        SessionEntity session = new SessionEntity(S1, Set.of(ROOM));
        PlayerSessionJpaEntity entity = PlayerSessionsJpaEntityMapper.toEntity(PLAYER, session);
        SessionEntity updated = new SessionEntity(S1, Set.of(TICKET));

        PlayerSessionsJpaEntityMapper.applyChannels(updated, entity);
        PlayerSessions restored = PlayerSessionsJpaEntityMapper.toAggregate("u1", List.of(entity));

        assertThat(restored.holds(ROOM)).isFalse();
        assertThat(restored.holds(TICKET)).isTrue();
    }
}
