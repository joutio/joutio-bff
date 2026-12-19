package com.joutio.bff.session.infrastructure.out.persistence.repository;

import com.joutio.bff.session.infrastructure.out.persistence.entity.PlayerSessionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerSessionJpaRepository extends JpaRepository<PlayerSessionJpaEntity, String> {

    List<PlayerSessionJpaEntity> findByPlayerId(String playerId);

    List<PlayerSessionJpaEntity> findByHost(String host);
}
