package com.joutio.bff.infrastructure.out.persistence.adapter;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import com.joutio.bff.domain.port.out.PresenceSessionRepositoryPort;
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

    private static final RowMapper<Session> SESSION = (row, _) -> new Session(
            row.getString("session_id"),
            new Scope(row.getString("player_id"), row.getString("room_id")));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public PresenceSessionRepositoryAdapter(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public boolean open(Session session, String instanceId, Instant at) {
        Boolean first = transactions.execute(_ -> {
            lock(session.scope());
            int open = count(session.scope());
            int inserted = jdbc.update("""
                            insert into presence_session (session_id, player_id, room_id, instance_id, renewed_at)
                            values (?, ?, ?, ?, ?)
                            on conflict (session_id, (coalesce(room_id, ''))) do nothing
                            """,
                    session.sessionId(),
                    session.scope().playerId(),
                    session.scope().roomId(),
                    instanceId,
                    Timestamp.from(at));
            return inserted == 1 && open == 0;
        });
        return Boolean.TRUE.equals(first);
    }

    @Override
    public boolean close(Session session) {
        Boolean last = transactions.execute(_ -> {
            lock(session.scope());
            int deleted = jdbc.update("""
                            delete from presence_session
                            where session_id = ? and coalesce(room_id, '') = coalesce(?, '')
                            """,
                    session.sessionId(),
                    session.scope().roomId());
            return deleted == 1 && count(session.scope()) == 0;
        });
        return Boolean.TRUE.equals(last);
    }

    @Override
    public List<Session> sessionsOf(String sessionId) {
        return jdbc.query("select session_id, player_id, room_id from presence_session where session_id = ?",
                SESSION,
                sessionId);
    }

    @Override
    public void renew(String instanceId, Instant at) {
        jdbc.update("update presence_session set renewed_at = ? where instance_id = ?",
                Timestamp.from(at),
                instanceId);
    }

    @Override
    public List<Session> staleSince(Instant before) {
        return jdbc.query("select session_id, player_id, room_id from presence_session where renewed_at < ?",
                SESSION,
                Timestamp.from(before));
    }

    @Override
    public List<Session> leftBy(String instanceId, Instant before) {
        return jdbc.query("""
                        select session_id, player_id, room_id from presence_session
                        where instance_id = ? and renewed_at < ?
                        """,
                SESSION,
                instanceId,
                Timestamp.from(before));
    }

    private void lock(Scope scope) {
        String key = scope.playerId() + ":" + scope.roomId();
        jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?, 0))", key);
    }

    private int count(Scope scope) {
        Integer open = jdbc.queryForObject("""
                        select count(*) from presence_session
                        where player_id = ? and coalesce(room_id, '') = coalesce(?, '')
                        """,
                Integer.class,
                scope.playerId(),
                scope.roomId());
        if (open == null) {
            return 0;
        }
        return open;
    }
}
