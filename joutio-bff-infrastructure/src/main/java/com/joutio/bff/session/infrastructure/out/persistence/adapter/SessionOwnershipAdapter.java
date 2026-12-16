package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.port.out.SessionOwnershipPort;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionReference;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PodLeaseJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionOwnerJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PodLeaseJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.SessionOwnerJpaRepository;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * La propriété technique des sessions : le pod courant possède un bail ({@code pod_lease}) renouvelé par la maintenance,
 * et chaque session ouverte sur ce pod a une ligne {@code session_owner}. Les baux expirés désignent les sessions à
 * fermer.
 */
@Component
@SecondaryAdapter
public class SessionOwnershipAdapter implements SessionOwnershipPort {

    private final SessionOwnerJpaRepository owners;
    private final PodLeaseJpaRepository leases;
    private final String localPod;
    private final Clock clock;
    private final Duration leaseExpiry;

    @Autowired
    public SessionOwnershipAdapter(SessionOwnerJpaRepository owners,
                                   PodLeaseJpaRepository leases,
                                   @Value("${spring.application.name:joutio-bff}") String applicationName,
                                   @Value("${HOSTNAME:localhost}") String hostname,
                                   @Value("${joutio.session.lease-expiry:90s}") Duration leaseExpiry) {
        this(owners, leases, applicationName + ":" + hostname, Clock.systemUTC(), leaseExpiry);
    }

    SessionOwnershipAdapter(SessionOwnerJpaRepository owners,
                            PodLeaseJpaRepository leases,
                            String localPod,
                            Clock clock,
                            Duration leaseExpiry) {
        this.owners = owners;
        this.leases = leases;
        this.localPod = localPod;
        this.clock = clock;
        this.leaseExpiry = leaseExpiry;
    }

    @Override
    @Transactional
    public void heartbeat() {
        Instant now = clock.instant();
        PodLeaseJpaEntity lease = leases.findById(localPod)
                .orElseGet(() -> new PodLeaseJpaEntity(localPod, now));
        lease.setLastSeenAt(now);
        leases.save(lease);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionReference> abandonedSessions() {
        Instant before = clock.instant().minus(leaseExpiry);
        List<String> expiredPods = leases.findByLastSeenAtBefore(before).stream()
                .map(PodLeaseJpaEntity::getPod)
                .toList();
        if (expiredPods.isEmpty()) {
            return List.of();
        }
        return owners.findByPodIn(expiredPods).stream()
                .map(SessionOwnershipAdapter::toReference)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionReference> previousIncarnationSessions() {
        return owners.findByPod(localPod).stream()
                .map(SessionOwnershipAdapter::toReference)
                .toList();
    }

    private static SessionReference toReference(SessionOwnerJpaEntity owner) {
        return new SessionReference(new PlayerIdentifier(owner.getPlayerId()),
                new SessionIdentifier(owner.getSessionId()));
    }
}
