package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionOwnerJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.mapper.PlayerSessionsJpaEntityMapper;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PlayerSessionsJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.SessionOwnerJpaRepository;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les sessions d'un joueur sur JPA : la racine {@code player_sessions} porte la version optimiste du joueur, les
 * sessions et canaux sont ses lignes. Une mise à jour conflictuelle est rejouée dans une transaction neuve ; la
 * fonction reçue doit donc être pure.
 */
@Repository
@SecondaryAdapter
public class PlayerSessionsRepositoryAdapter implements Sessions {

    private static final int MAX_ATTEMPTS = 3;

    private final PlayerSessionsJpaRepository roots;
    private final PlayerSessionJpaRepository sessions;
    private final SessionOwnerJpaRepository owners;
    private final TransactionTemplate transactions;
    private final String localPod;
    private final Clock clock;

    @Autowired
    public PlayerSessionsRepositoryAdapter(PlayerSessionsJpaRepository roots,
                                           PlayerSessionJpaRepository sessions,
                                           SessionOwnerJpaRepository owners,
                                           TransactionTemplate transactions,
                                           @Value("${spring.application.name:joutio-bff}") String applicationName,
                                           @Value("${HOSTNAME:localhost}") String hostname) {
        this(roots, sessions, owners, transactions, applicationName + ":" + hostname, Clock.systemUTC());
    }

    PlayerSessionsRepositoryAdapter(PlayerSessionsJpaRepository roots,
                                    PlayerSessionJpaRepository sessions,
                                    SessionOwnerJpaRepository owners,
                                    TransactionTemplate transactions,
                                    String localPod,
                                    Clock clock) {
        this.roots = roots;
        this.sessions = sessions;
        this.owners = owners;
        this.transactions = transactions;
        this.localPod = localPod;
        this.clock = clock;
    }

    @Override
    public <T> T update(PlayerIdentifier playerId, Function<PlayerSessions, T> change) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(_ -> apply(playerId, change));
            } catch (OptimisticLockingFailureException | DataIntegrityViolationException conflict) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw conflict;
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSubscribed(PlayerIdentifier playerId, SessionChannel channel) {
        PlayerSessions aggregate = PlayerSessionsJpaEntityMapper.toAggregate(playerId.value(),
                sessions.findByPlayerId(playerId.value()));
        return aggregate.holds(channel);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasSessions(PlayerIdentifier playerId) {
        return !sessions.findByPlayerId(playerId.value()).isEmpty();
    }

    private <T> T apply(PlayerIdentifier playerId, Function<PlayerSessions, T> change) {
        Instant now = clock.instant();
        PlayerSessionsJpaEntity root = roots.findById(playerId.value()).orElse(null);
        boolean created = root == null;
        if (created) {
            root = new PlayerSessionsJpaEntity(playerId.value(), now);
            roots.saveAndFlush(root);
        }
        List<PlayerSessionJpaEntity> existing = sessions.findByPlayerId(playerId.value());
        PlayerSessions aggregate = PlayerSessionsJpaEntityMapper.toAggregate(playerId.value(), existing);
        T result = change.apply(aggregate);
        syncSessions(playerId, existing, aggregate);
        if (!created) {
            root.setUpdatedAt(now);
            roots.saveAndFlush(root);
        }
        return result;
    }

    private void syncSessions(PlayerIdentifier playerId,
                              List<PlayerSessionJpaEntity> existing,
                              PlayerSessions aggregate) {
        Map<String, PlayerSessionJpaEntity> existingById = existing.stream()
                .collect(Collectors.toMap(PlayerSessionJpaEntity::getSessionId, Function.identity()));
        Set<String> nextIds = aggregate.sessions().stream()
                .map(session -> session.getId().value())
                .collect(Collectors.toSet());
        existing.stream()
                .filter(entity -> !nextIds.contains(entity.getSessionId()))
                .forEach(sessions::delete);
        for (SessionEntity session : aggregate.sessions()) {
            PlayerSessionJpaEntity entity = existingById.get(session.getId().value());
            if (entity == null) {
                PlayerSessionJpaEntity created = PlayerSessionsJpaEntityMapper.toEntity(playerId, session);
                sessions.saveAndFlush(created);
                ensureOwned(created);
            } else {
                PlayerSessionsJpaEntityMapper.applyChannels(session, entity);
                sessions.saveAndFlush(entity);
            }
        }
    }

    private void ensureOwned(PlayerSessionJpaEntity entity) {
        if (!owners.existsById(entity.getSessionId())) {
            owners.save(new SessionOwnerJpaEntity(entity.getSessionId(), entity.getPlayerId(), localPod));
        }
    }
}
