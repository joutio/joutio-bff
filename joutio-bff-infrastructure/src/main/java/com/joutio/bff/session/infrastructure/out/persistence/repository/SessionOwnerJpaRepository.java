package com.joutio.bff.session.infrastructure.out.persistence.repository;

import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionOwnerJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SessionOwnerJpaRepository extends JpaRepository<SessionOwnerJpaEntity, String> {

    List<SessionOwnerJpaEntity> findByPod(String pod);

    List<SessionOwnerJpaEntity> findByPodIn(Collection<String> pods);
}
