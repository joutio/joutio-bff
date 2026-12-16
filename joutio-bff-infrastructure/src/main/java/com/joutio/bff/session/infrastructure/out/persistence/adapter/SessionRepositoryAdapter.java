package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.infrastructure.out.persistence.mapper.SessionJpaEntityMapper;
import com.joutio.bff.session.infrastructure.out.persistence.repository.SessionJpaRepository;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@SecondaryAdapter
@Transactional
public class SessionRepositoryAdapter implements Sessions {

    private final SessionJpaRepository repository;

    public SessionRepositoryAdapter(SessionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Session> findById(SessionIdentifier id) {
        return repository.findById(id.value()).map(SessionJpaEntityMapper::toAggregate);
    }

    @Override
    public void save(Session session) {
        repository.save(SessionJpaEntityMapper.toEntity(session));
    }

    @Override
    public void delete(Session session) {
        repository.deleteById(session.getId().value());
    }

    @Override
    public List<Session> findStale(Instant before) {
        return repository.findByRenewedAtBefore(before).stream()
                .map(SessionJpaEntityMapper::toAggregate)
                .toList();
    }

    @Override
    public List<Session> findByPod(SessionInstance pod) {
        return repository.findByPod(pod.value()).stream()
                .map(SessionJpaEntityMapper::toAggregate)
                .toList();
    }

    @Override
    public void renew(SessionInstance pod, Instant at) {
        repository.renew(pod.value(), at);
    }

    @Override
    public int countByPlayer(PlayerIdentifier playerId) {
        return Math.toIntExact(repository.countByPlayerId(playerId.value()));
    }

    @Override
    public int countByPlayerAndChannel(PlayerIdentifier playerId, PresenceChannel channel) {
        long count = repository.countByPlayerIdAndChannel(playerId.value(), channel.destination());
        return Math.toIntExact(count);
    }
}
