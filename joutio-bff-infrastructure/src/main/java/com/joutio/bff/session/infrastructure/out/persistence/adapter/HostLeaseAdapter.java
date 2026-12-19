package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.application.port.out.HostLeasePort;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PodLeaseJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PodLeaseJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Le bail des instances du BFF (table {@code pod_lease}) : renouvelé par la maintenance de chaque instance ; un bail non
 * renouvelé depuis {@code joutio.session.lease-expiry} (90 s) désigne une instance morte.
 */
@Component
@SecondaryAdapter
public class HostLeaseAdapter implements HostLeasePort {

    private final PodLeaseJpaRepository leases;
    private final Duration leaseExpiry;

    public HostLeaseAdapter(PodLeaseJpaRepository leases,
                            @Value("${joutio.session.lease-expiry:90s}") Duration leaseExpiry) {
        this.leases = leases;
        this.leaseExpiry = leaseExpiry;
    }

    @Override
    @Transactional
    public void renew(HostIdentifier host, Instant at) {
        PodLeaseJpaEntity lease = leases.findById(host.value())
                .orElseGet(() -> new PodLeaseJpaEntity(host.value(), at));
        lease.setLastSeenAt(at);
        leases.save(lease);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HostIdentifier> expiredHosts(Instant at) {
        return leases.findByLastSeenAtBefore(at.minus(leaseExpiry)).stream()
                .map(lease -> new HostIdentifier(lease.getPod()))
                .toList();
    }
}
