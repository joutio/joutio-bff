package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSession;
import com.joutio.bff.session.domain.model.PlayerSessionsChange;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.domain.port.out.PlayerSessionsRepositoryPort;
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
import java.util.function.Function;

/**
 * Table {@code player_session}, une ligne par session et par portée. Le changement des sessions d'un joueur prend un
 * verrou transactionnel sur le joueur ({@code pg_advisory_xact_lock}) : deux pods qui ouvrent ou ferment des sessions
 * du même joueur décident l'un après l'autre, si bien qu'il n'y a qu'une première et qu'une dernière session par
 * portée. Seules les lignes ajoutées ou retirées sont écrites : le renouvellement d'un pod n'est jamais écrasé.
 */
@Repository
@SecondaryAdapter
public class PlayerSessionsRepositoryAdapter implements PlayerSessionsRepositoryPort {

    private static final RowMapper<PlayerSession> SESSION = (row, _) -> session(
            row.getString("session_id"),
            row.getString("room_id"),
            row.getString("instance_id"),
            row.getTimestamp("renewed_at").toInstant());
    private static final RowMapper<PlayerIdentifier> PLAYER = (row, _) -> new PlayerIdentifier(row.getString("player_id"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public PlayerSessionsRepositoryAdapter(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public List<PresenceSignal> update(PlayerIdentifier playerId,
                                       Function<PlayerSessionsSnapshot, PlayerSessionsChange> change) {
        List<PresenceSignal> signals = transactions.execute(_ -> {
            jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?, 0))", playerId.value());
            List<PlayerSession> current = jdbc.query("""
                            select session_id, room_id, instance_id, renewed_at from player_session
                            where player_id = ?
                            """,
                    SESSION,
                    playerId.value());
            PlayerSessionsChange changed = change.apply(new PlayerSessionsSnapshot(playerId, current));
            List<PlayerSession> next = changed.sessions().sessions();
            for (PlayerSession removed : missingFrom(current, next)) {
                delete(removed);
            }
            for (PlayerSession added : missingFrom(next, current)) {
                insert(playerId, added);
            }
            return changed.signals();
        });
        if (signals == null) {
            return List.of();
        }
        return signals;
    }

    @Override
    public List<PlayerIdentifier> playersOf(SessionIdentifier sessionId) {
        return jdbc.query("select distinct player_id from player_session where session_id = ?",
                PLAYER,
                sessionId.value());
    }

    @Override
    public void renew(SessionInstance instance, Instant at) {
        jdbc.update("update player_session set renewed_at = ? where instance_id = ?",
                Timestamp.from(at),
                instance.value());
    }

    @Override
    public List<PlayerIdentifier> staleSince(Instant before) {
        return jdbc.query("select distinct player_id from player_session where renewed_at < ?",
                PLAYER,
                Timestamp.from(before));
    }

    @Override
    public List<PlayerIdentifier> leftBy(SessionInstance instance, Instant before) {
        return jdbc.query("""
                        select distinct player_id from player_session
                        where instance_id = ? and renewed_at < ?
                        """,
                PLAYER,
                instance.value(),
                Timestamp.from(before));
    }

    /** Les sessions de {@code sessions} dont aucune de {@code others} n'occupe la place (session et portée). */
    private static List<PlayerSession> missingFrom(List<PlayerSession> sessions, List<PlayerSession> others) {
        return sessions.stream()
                .filter(session -> others.stream().noneMatch(session::sameSlot))
                .toList();
    }

    private void insert(PlayerIdentifier playerId, PlayerSession session) {
        jdbc.update("""
                        insert into player_session (session_id, player_id, room_id, instance_id, renewed_at)
                        values (?, ?, ?, ?, ?)
                        on conflict (session_id, (coalesce(room_id, ''))) do nothing
                        """,
                session.sessionId().value(),
                playerId.value(),
                roomId(session),
                session.instance().value(),
                Timestamp.from(session.renewedAt()));
    }

    private void delete(PlayerSession session) {
        jdbc.update("""
                        delete from player_session
                        where session_id = ? and coalesce(room_id, '') = coalesce(?, '')
                        """,
                session.sessionId().value(),
                roomId(session));
    }

    /** La colonne {@code room_id} : nulle pour la portée de la connexion. */
    private static @Nullable String roomId(PlayerSession session) {
        RoomIdentifier roomId = session.roomId();
        if (roomId == null) {
            return null;
        }
        return roomId.value();
    }

    private static PlayerSession session(String sessionId, @Nullable String roomId, String instance, Instant renewedAt) {
        RoomIdentifier room = null;
        if (roomId != null) {
            room = new RoomIdentifier(roomId);
        }
        return new PlayerSession(new SessionIdentifier(sessionId), room, new SessionInstance(instance), renewedAt);
    }
}
