package com.joutio.bff.session.infrastructure.out.persistence.repository;

import com.joutio.bff.session.infrastructure.out.persistence.entity.PodLeaseJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface PodLeaseJpaRepository extends JpaRepository<PodLeaseJpaEntity, String> {

    List<PodLeaseJpaEntity> findByLastSeenAtBefore(Instant before);
}
