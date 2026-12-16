package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Le bail de vivacité d'une instance du BFF (table {@code pod_lease}). */
@Entity
@Table(name = "pod_lease")
@Getter
@Setter
@NoArgsConstructor
public class PodLeaseJpaEntity {

    @Id
    @Column(name = "pod", nullable = false, length = 255)
    private String pod;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    public PodLeaseJpaEntity(String pod, Instant lastSeenAt) {
        this.pod = pod;
        this.lastSeenAt = lastSeenAt;
    }
}
