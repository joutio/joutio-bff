package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.mapper.PlayerSessionsJpaEntityMapper;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionsJpaRepository;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les sessions d'un joueur sur JPA : la racine {@code player_sessions} porte la version optimiste du joueur, les
 * sessions et leurs abonnements sont ses lignes. Un enregistrement dont la version n'est plus celle lue (ou qu'une
 * écriture concurrente devance) est refusé en {@link BffError#AGGREGATE_VERSION_CONFLICT}.
 */
@Repository
@SecondaryAdapter
public class PlayerSessionsRepositoryAdapter implements Sessions {

    private final PlayerSessionsJpaRepository roots;
    private final PlayerSessionJpaRepository sessions;
    private final TransactionTemplate transactions;
    private final Clock clock;

    @Autowired
    public PlayerSessionsRepositoryAdapter(PlayerSessionsJpaRepository roots,
                                           PlayerSessionJpaRepository sessions,
                                           TransactionTemplate transactions) {
        this(roots, sessions, transactions, Clock.systemUTC());
    }

    PlayerSessionsRepositoryAdapter(PlayerSessionsJpaRepository roots,
                                    PlayerSessionJpaRepository sessions,
                                    TransactionTemplate transactions,
                                    Clock clock) {
        this.roots = roots;
        this.sessions = sessions;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlayerSessions> findById(PlayerIdentifier playerId) {
        return roots.findById(playerId.value())
                .map(root -> PlayerSessionsJpaEntityMapper.toAggregate(root,
                        sessions.findByPlayerId(playerId.value())));
    }

    @Override
    public void save(PlayerSessions aggregate) {
        try {
            transactions.executeWithoutResult(_ -> write(aggregate));
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException concurrent) {
            throw conflict(aggregate);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> findPlayersHostedBy(HostIdentifier host) {
        return sessions.findByHost(host.value()).stream()
                .map(PlayerSessionJpaEntity::getPlayerId)
                .distinct()
                .map(PlayerIdentifier::new)
                .toList();
    }

    private void write(PlayerSessions aggregate) {
        String playerId = aggregate.getId().value();
        Instant now = clock.instant();
        Optional<PlayerSessionsJpaEntity> stored = roots.findById(playerId);
        Optional<Long> read = aggregate.version();
        boolean stale = read.isEmpty()
                ? stored.isPresent()
                : stored.map(root -> root.getVersion() != read.get()).orElse(true);
        if (stale) {
            throw conflict(aggregate);
        }
        PlayerSessionsJpaEntity root = stored.orElseGet(() -> roots.saveAndFlush(
                new PlayerSessionsJpaEntity(playerId, now)));
        writeSessions(aggregate, sessions.findByPlayerId(playerId));
        root.setUpdatedAt(now);
        roots.saveAndFlush(root);
    }

    private void writeSessions(PlayerSessions aggregate, List<PlayerSessionJpaEntity> existing) {
        Map<String, PlayerSessionJpaEntity> existingById = existing.stream()
                .collect(Collectors.toMap(PlayerSessionJpaEntity::getSessionId, Function.identity()));
        Set<String> kept = aggregate.sessions().stream()
                .map(session -> session.getId().value())
                .collect(Collectors.toSet());
        existing.stream()
                .filter(entity -> !kept.contains(entity.getSessionId()))
                .forEach(sessions::delete);
        for (SessionEntity session : aggregate.sessions()) {
            PlayerSessionJpaEntity entity = existingById.get(session.getId().value());
            if (entity == null) {
                sessions.save(PlayerSessionsJpaEntityMapper.toEntity(aggregate.getId(), session));
            } else {
                PlayerSessionsJpaEntityMapper.apply(session, entity);
                sessions.save(entity);
            }
        }
    }

    private static BffProblem conflict(PlayerSessions aggregate) {
        return BffError.AGGREGATE_VERSION_CONFLICT.problem().with("playerId", aggregate.getId().value());
    }
}
