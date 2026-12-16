package com.joutio.bff.presence.infrastructure.out.persistence.adapter;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.model.PresenceInstance;
import com.joutio.bff.presence.domain.model.PresenceScope;
import com.joutio.bff.presence.domain.model.PresenceSession;
import com.joutio.bff.presence.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * Table {@code presence_session}. L'ouverture et la fermeture prennent un verrou transactionnel sur la portée
 * ({@code pg_advisory_xact_lock}) : deux pods qui ouvrent ou ferment la même portée en même temps décident l'un après
 * l'autre, si bien qu'il n'y a qu'une première et qu'une dernière session.
 */
@Repository
@SecondaryAdapter
public class PresenceSessionRepositoryAdapter implements PresenceSessionRepositoryPort {

    private static final RowMapper<PresenceSession> SESSION = (row, _) -> session(
            row.getString("session_id"),
            row.getString("player_id"),
            row.getString("room_id"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public PresenceSessionRepositoryAdapter(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public boolean open(PresenceSession session, PresenceInstance instance, Instant at) {
        Boolean first = transactions.execute(_ -> {
            lock(session.scope());
            int open = count(session.scope());
            int inserted = jdbc.update("""
                            insert into presence_session (session_id, player_id, room_id, instance_id, renewed_at)
                            values (?, ?, ?, ?, ?)
                            on conflict (session_id, (coalesce(room_id, ''))) do nothing
                            """,
                    session.sessionId().value(),
                    session.scope().playerId().value(),
                    roomId(session.scope()),
                    instance.value(),
                    Timestamp.from(at));
            return inserted == 1 && open == 0;
        });
        return Boolean.TRUE.equals(first);
    }

    @Override
    public boolean close(PresenceSession session) {
        Boolean last = transactions.execute(_ -> {
            lock(session.scope());
            int deleted = jdbc.update("""
                            delete from presence_session
                            where session_id = ? and coalesce(room_id, '') = coalesce(?, '')
                            """,
                    session.sessionId().value(),
                    roomId(session.scope()));
            return deleted == 1 && count(session.scope()) == 0;
        });
        return Boolean.TRUE.equals(last);
    }

    @Override
    public List<PresenceSession> sessionsOf(PresenceSessionIdentifier sessionId) {
        return jdbc.query("select session_id, player_id, room_id from presence_session where session_id = ?",
                SESSION,
                sessionId.value());
    }

    @Override
    public void renew(PresenceInstance instance, Instant at) {
        jdbc.update("update presence_session set renewed_at = ? where instance_id = ?",
                Timestamp.from(at),
                instance.value());
    }

    @Override
    public List<PresenceSession> staleSince(Instant before) {
        return jdbc.query("select session_id, player_id, room_id from presence_session where renewed_at < ?",
                SESSION,
                Timestamp.from(before));
    }

    @Override
    public List<PresenceSession> leftBy(PresenceInstance instance, Instant before) {
        return jdbc.query("""
                        select session_id, player_id, room_id from presence_session
                        where instance_id = ? and renewed_at < ?
                        """,
                SESSION,
                instance.value(),
                Timestamp.from(before));
    }

    private void lock(PresenceScope scope) {
        String key = scope.playerId().value() + ":" + roomId(scope);
        jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?, 0))", key);
    }

    private int count(PresenceScope scope) {
        Integer open = jdbc.queryForObject("""
                        select count(*) from presence_session
                        where player_id = ? and coalesce(room_id, '') = coalesce(?, '')
                        """,
                Integer.class,
                scope.playerId().value(),
                roomId(scope));
        if (open == null) {
            return 0;
        }
        return open;
    }

    /** La colonne {@code room_id} : nulle pour la portée de la connexion. */
    private static @Nullable String roomId(PresenceScope scope) {
        if (scope.isConnection()) {
            return null;
        }
        return scope.roomId().value();
    }

    private static PresenceSession session(String sessionId, String playerId, @Nullable String roomId) {
        PlayerIdentifier player = new PlayerIdentifier(playerId);
        PresenceScope scope = PresenceScope.connection(player);
        if (roomId != null) {
            scope = PresenceScope.room(player, new RoomIdentifier(roomId));
        }
        return new PresenceSession(new PresenceSessionIdentifier(sessionId), scope);
    }
}
