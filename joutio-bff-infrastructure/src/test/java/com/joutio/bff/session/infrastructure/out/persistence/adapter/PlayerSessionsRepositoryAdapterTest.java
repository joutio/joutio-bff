package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.AbandonSessionsCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.mapper.PlayerSessionsJpaEntityMapper;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionsJpaRepository;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'enregistrement d'un joueur : racine versionnée, sessions et abonnements, refus d'une version dépassée. */
class PlayerSessionsRepositoryAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final HostIdentifier POD1 = new HostIdentifier("joutio-bff:pod-1");
    private static final SessionChannel ROOM = new SessionChannel("/topic/rooms/r1/presence");

    private final PlayerSessionsJpaRepository roots = mock(PlayerSessionsJpaRepository.class);
    private final PlayerSessionJpaRepository sessions = mock(PlayerSessionJpaRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final PlayerSessionsRepositoryAdapter adapter = new PlayerSessionsRepositoryAdapter(
            roots,
            sessions,
            new TransactionTemplate(transactionManager),
            Clock.fixed(NOW, ZoneOffset.UTC));

    PlayerSessionsRepositoryAdapterTest() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    @Test
    void a_player_never_saved_gets_its_root_its_sessions_and_their_subscriptions() {
        when(roots.findById("u1")).thenReturn(Optional.empty());
        when(roots.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(sessions.findByPlayerId("u1")).thenReturn(List.of());
        PlayerSessions aggregate = PlayerSessions.empty(PLAYER);
        aggregate.handle(new OpenSessionCommand(PLAYER, S1, POD1, NOW));
        aggregate.handle(new SubscribeChannelCommand(PLAYER, S1, new SubscriptionIdentifier("sub-1"), ROOM, NOW));

        adapter.save(aggregate);

        ArgumentCaptor<PlayerSessionJpaEntity> session = ArgumentCaptor.forClass(PlayerSessionJpaEntity.class);
        verify(sessions).save(session.capture());
        assertThat(session.getValue().getHost()).isEqualTo("joutio-bff:pod-1");
        assertThat(session.getValue().getSubscriptions()).hasSize(1);
    }

    @Test
    void a_closed_session_is_deleted_and_the_root_updated() {
        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW.minusSeconds(10));
        root.setVersion(2);
        PlayerSessionJpaEntity existing = PlayerSessionsJpaEntityMapper.toEntity(PLAYER, SessionEntity.opened(S1, POD1));
        when(roots.findById("u1")).thenReturn(Optional.of(root));
        when(sessions.findByPlayerId("u1")).thenReturn(List.of(existing));
        PlayerSessions aggregate = PlayerSessions.restore(PLAYER, 2, List.of(SessionEntity.opened(S1, POD1)));
        aggregate.handle(new AbandonSessionsCommand(PLAYER, POD1, NOW));

        adapter.save(aggregate);

        verify(sessions).delete(existing);
        verify(roots).saveAndFlush(root);
        assertThat(root.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void a_version_no_longer_current_is_refused() {
        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW);
        root.setVersion(3);
        when(roots.findById("u1")).thenReturn(Optional.of(root));

        assertConflict(PlayerSessions.restore(PLAYER, 2, List.of()));
        assertConflict(PlayerSessions.empty(PLAYER));
        verify(roots, never()).saveAndFlush(any());
    }

    @Test
    void a_concurrent_write_is_refused() {
        PlayerSessionsJpaEntity root = new PlayerSessionsJpaEntity("u1", NOW);
        when(roots.findById("u1")).thenReturn(Optional.of(root));
        when(sessions.findByPlayerId("u1")).thenReturn(List.of());
        when(roots.saveAndFlush(root))
                .thenThrow(new ObjectOptimisticLockingFailureException(PlayerSessionsJpaEntity.class, "u1"));

        assertConflict(PlayerSessions.restore(PLAYER, 0, List.of()));
    }

    @Test
    void the_players_hosted_by_an_instance_are_listed_once() {
        when(sessions.findByHost("joutio-bff:pod-1")).thenReturn(List.of(
                PlayerSessionsJpaEntityMapper.toEntity(PLAYER, SessionEntity.opened(S1, POD1)),
                PlayerSessionsJpaEntityMapper.toEntity(PLAYER, SessionEntity.opened(new SessionIdentifier("s2"), POD1))));

        assertThat(adapter.findPlayersHostedBy(POD1)).containsExactly(PLAYER);
    }

    private void assertConflict(PlayerSessions aggregate) {
        assertThatThrownBy(() -> adapter.save(aggregate))
                .isInstanceOfSatisfying(BffProblem.class,
                        problem -> assertThat(problem.error()).isEqualTo(BffError.AGGREGATE_VERSION_CONFLICT));
    }
}
