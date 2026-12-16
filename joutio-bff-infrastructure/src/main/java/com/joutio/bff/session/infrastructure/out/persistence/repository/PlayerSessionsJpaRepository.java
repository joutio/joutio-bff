package com.joutio.bff.session.infrastructure.out.persistence.repository;

import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionsJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerSessionsJpaRepository extends JpaRepository<PlayerSessionsJpaEntity, String> {
}
