package com.joutio.bff.session.infrastructure.out.persistence.adapter;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionReference;
import com.joutio.bff.session.infrastructure.out.persistence.entity.PodLeaseJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionOwnerJpaEntity;
import com.joutio.bff.session.infrastructure.out.persistence.repository.PodLeaseJpaRepository;
import com.joutio.bff.session.infrastructure.out.persistence.repository.SessionOwnerJpaRepository;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La propriété technique : bail du pod courant, sessions des pods expirés et incarnation précédente. */
class SessionOwnershipAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final Duration EXPIRY = Duration.ofSeconds(90);

    private final SessionOwnerJpaRepository owners = mock(SessionOwnerJpaRepository.class);
    private final PodLeaseJpaRepository leases = mock(PodLeaseJpaRepository.class);
    private final SessionOwnershipAdapter adapter = new SessionOwnershipAdapter(
            owners,
            leases,
            "joutio-bff:pod-1",
            Clock.fixed(NOW, ZoneOffset.UTC),
            EXPIRY);

    @Test
    void heartbeat_creates_the_local_pod_lease_with_the_current_time() {
        when(leases.findById("joutio-bff:pod-1")).thenReturn(Optional.empty());

        adapter.heartbeat();

        ArgumentCaptor<PodLeaseJpaEntity> lease = ArgumentCaptor.forClass(PodLeaseJpaEntity.class);
        verify(leases).save(lease.capture());
        assertThat(lease.getValue().getPod()).isEqualTo("joutio-bff:pod-1");
        assertThat(lease.getValue().getLastSeenAt()).isEqualTo(NOW);
    }

    @Test
    void abandoned_sessions_come_from_expired_pod_leases() {
        when(leases.findByLastSeenAtBefore(NOW.minus(EXPIRY)))
                .thenReturn(List.of(new PodLeaseJpaEntity("joutio-bff:dead", NOW.minusSeconds(120))));
        when(owners.findByPodIn(List.of("joutio-bff:dead")))
                .thenReturn(List.of(new SessionOwnerJpaEntity("s1", "u1", "joutio-bff:dead")));

        List<SessionReference> references = adapter.abandonedSessions();

        assertThat(references).containsExactly(
                new SessionReference(new PlayerIdentifier("u1"), new SessionIdentifier("s1")));
    }

    @Test
    void previous_incarnation_sessions_are_the_local_pod_sessions() {
        when(owners.findByPod("joutio-bff:pod-1"))
                .thenReturn(List.of(new SessionOwnerJpaEntity("s2", "u2", "joutio-bff:pod-1")));

        List<SessionReference> references = adapter.previousIncarnationSessions();

        assertThat(references).containsExactly(
                new SessionReference(new PlayerIdentifier("u2"), new SessionIdentifier("s2")));
    }
}
