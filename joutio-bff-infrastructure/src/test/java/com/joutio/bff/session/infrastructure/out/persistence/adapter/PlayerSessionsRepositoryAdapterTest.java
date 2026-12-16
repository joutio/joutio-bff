package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionOwnerJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.mapper.PlayerSessionsJpaEntityMapper;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionsJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.SessionOwnerJpaRepository;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La mise à jour atomique d'un joueur : sessions, canaux, propriété technique et rejeu sur conflit optimiste. */
class PlayerSessionsRepositoryAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));

    private final PlayerSessionsJpaRepository roots = mock(PlayerSessionsJpaRepository.class);
    private final PlayerSessionJpaRepository sessions = mock(PlayerSessionJpaRepository.class);
    private final SessionOwnerJpaRepository owners = mock(SessionOwnerJpaRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final PlayerSessionsRepositoryAdapter adapter = new PlayerSessionsRepositoryAdapter(
            roots,
            sessions,
            owners,
            new TransactionTemplate(transactionManager),
            "joutio-bff:pod-1",
            Clock.fixed(NOW, ZoneOffset.UTC));

    PlayerSessionsRepositoryAdapterTest() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    @Test
    void opening_and_subscribing_persists_the_session_its_channel_and_its_owner() {
        when(roots.findById("u1")).thenReturn(Optional.empty());
        when(sessions.findByPlayerId("u1")).thenReturn(List.of());
        when(owners.existsById("s1")).thenReturn(false);

        String result = adapter.update(PLAYER, state -> {
            state.open(S1);
            state.subscribe(S1, ROOM);
            return "done";
        });

        assertThat(result).isEqualTo("done");
        ArgumentCaptor<PlayerSessionsJpaEntity> root = ArgumentCaptor.forClass(PlayerSessionsJpaEntity.class);
        verify(roots).saveAndFlush(root.capture());
        assertThat(root.getValue().getPlayerId()).isEqualTo("u1");
        ArgumentCaptor<PlayerSessionJpaEntity> session = ArgumentCaptor.forClass(PlayerSessionJpaEntity.class);
        verify(sessions).saveAndFlush(session.capture());
        assertThat(session.getValue().getSessionId()).isEqualTo("s1");
        assertThat(session.getValue().getChannels()).hasSize(1);
        ArgumentCaptor<SessionOwnerJpaEntity> owner = ArgumentCaptor.forClass(SessionOwnerJpaEntity.class);
        verify(owners).save(owner.capture());
        assertThat(owner.getValue().getPod()).isEqualTo("joutio-bff:pod-1");
        assertThat(owner.getValue().getPlayerId()).isEqualTo("u1");
    }

    @Test
    void closing_a_session_deletes_it_and_updates_the_root() {
        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW.minusSeconds(10));
        PlayerSessionJpaEntity existing = PlayerSessionsJpaEntityMapper.toEntity(
                PLAYER,
                new SessionEntity(S1, Set.of(ROOM)));
        when(roots.findById("u1")).thenReturn(Optional.of(root));
        when(sessions.findByPlayerId("u1")).thenReturn(List.of(existing));

        PlayerSessions result = adapter.update(PLAYER, state -> {
            state.close(S1);
            return state;
        });

        assertThat(result.hasSessions()).isFalse();
        verify(sessions).delete(existing);
        verify(roots).saveAndFlush(root);
        assertThat(root.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void an_optimistic_conflict_replays_the_change_function() {
        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW);
        when(roots.findById("u1")).thenReturn(Optional.of(root));
        when(sessions.findByPlayerId("u1")).thenReturn(List.of());
        when(roots.saveAndFlush(root))
                .thenThrow(new ObjectOptimisticLockingFailureException(PlayerSessionsJpaEntity.class, "u1"))
                .thenReturn(root);
        AtomicInteger attempts = new AtomicInteger();

        adapter.update(PLAYER, state -> attempts.incrementAndGet());

        assertThat(attempts).hasValue(2);
    }
}
