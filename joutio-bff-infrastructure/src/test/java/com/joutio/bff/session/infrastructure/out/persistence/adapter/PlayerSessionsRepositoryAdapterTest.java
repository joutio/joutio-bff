package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.PlayerSessionsAggregate;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSession;
import com.joutio.bff.session.domain.model.PlayerSessionsChange;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La mise à jour d'un joueur verrouille, lit, applique l'agrégat et n'écrit que les lignes ajoutées ou retirées. */
class PlayerSessionsRepositoryAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionInstance POD = new SessionInstance("joutio-bff:pod-1");

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final PlayerSessionsRepositoryAdapter store = new PlayerSessionsRepositoryAdapter(jdbc, transactions);

    @SuppressWarnings("unchecked")
    PlayerSessionsRepositoryAdapterTest() {
        when(transactions.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void the_first_session_is_inserted_under_the_player_lock() {
        stored();

        List<PresenceSignal> signals = store.update(PLAYER, snapshot -> {
            PlayerSessionsAggregate sessions = PlayerSessionsAggregate.from(snapshot);
            List<PresenceSignal> opened = sessions.open(S1, POD, NOW);
            return new PlayerSessionsChange(sessions.snapshot(), opened);
        });

        assertThat(signals).containsExactly(PresenceSignal.online());
        var order = inOrder(jdbc);
        order.verify(jdbc).queryForList(contains("pg_advisory_xact_lock"), eq("u1"));
        order.verify(jdbc).query(contains("from player_session"), any(RowMapper.class), eq("u1"));
        order.verify(jdbc).update(contains("insert into player_session"),
                eq("s1"),
                eq("u1"),
                isNull(),
                eq("joutio-bff:pod-1"),
                eq(Timestamp.from(NOW)));
    }

    @Test
    void only_the_removed_session_is_deleted() {
        RoomIdentifier room = new RoomIdentifier("r1");
        stored(
                new PlayerSession(S1, null, POD, NOW),
                new PlayerSession(S1, room, POD, NOW),
                new PlayerSession(S2, null, POD, NOW));

        List<PresenceSignal> signals = store.update(PLAYER, snapshot -> {
            PlayerSessionsAggregate sessions = PlayerSessionsAggregate.from(snapshot);
            List<PresenceSignal> closed = sessions.close(S1);
            return new PlayerSessionsChange(sessions.snapshot(), closed);
        });

        assertThat(signals).containsExactly(PresenceSignal.roomLeft(room, RoomLeaveReason.OFFLINE));
        verify(jdbc).update(contains("delete from player_session"), eq("s1"), isNull());
        verify(jdbc).update(contains("delete from player_session"), eq("s1"), eq("r1"));
        verify(jdbc, never()).update(contains("delete from player_session"), eq("s2"), any());
        verify(jdbc, never()).update(contains("insert into player_session"), any(Object[].class));
    }

    @Test
    void renewal_touches_only_the_sessions_of_the_pod() {
        store.renew(POD, NOW);

        verify(jdbc).update(contains("set renewed_at"), eq(Timestamp.from(NOW)), eq("joutio-bff:pod-1"));
    }

    @SuppressWarnings("unchecked")
    private void stored(PlayerSession... sessions) {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("u1"))).thenReturn(List.of(sessions));
    }
}
