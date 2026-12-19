package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PodLeaseJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PodLeaseJpaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le bail des instances : renouvelé à l'instant donné, expiré au-delà du délai. */
class HostLeaseAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final Duration EXPIRY = Duration.ofSeconds(90);
    private static final HostIdentifier POD1 = new HostIdentifier("joutio-bff:pod-1");

    private final PodLeaseJpaRepository leases = mock(PodLeaseJpaRepository.class);
    private final HostLeaseAdapter adapter = new HostLeaseAdapter(leases, EXPIRY);

    @Test
    void renewing_creates_the_lease_of_the_host_at_the_given_instant() {
        when(leases.findById("joutio-bff:pod-1")).thenReturn(Optional.empty());

        adapter.renew(POD1, NOW);

        ArgumentCaptor<PodLeaseJpaEntity> lease = ArgumentCaptor.forClass(PodLeaseJpaEntity.class);
        verify(leases).save(lease.capture());
        assertThat(lease.getValue().getPod()).isEqualTo("joutio-bff:pod-1");
        assertThat(lease.getValue().getLastSeenAt()).isEqualTo(NOW);
    }

    @Test
    void expired_hosts_are_those_not_renewed_within_the_expiry() {
        when(leases.findByLastSeenAtBefore(NOW.minus(EXPIRY)))
                .thenReturn(List.of(new PodLeaseJpaEntity("joutio-bff:dead", NOW.minusSeconds(120))));

        assertThat(adapter.expiredHosts(NOW)).containsExactly(new HostIdentifier("joutio-bff:dead"));
    }
}
