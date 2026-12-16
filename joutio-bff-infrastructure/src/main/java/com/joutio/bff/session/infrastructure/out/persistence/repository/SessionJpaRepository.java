package com.joutio.bff.session.infrastructure.out.persistence.repository;

import com.joutio.bff.session.infrastructure.out.persistence.entity.SessionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SessionJpaRepository extends JpaRepository<SessionJpaEntity, String> {

    List<SessionJpaEntity> findByRenewedAtBefore(Instant before);

    List<SessionJpaEntity> findByPod(String pod);

    long countByPlayerId(String playerId);

    @Query("""
            select count(session) from SessionJpaEntity session join session.channels channel
            where session.playerId = :playerId and value(channel) = :channel
            """)
    long countByPlayerIdAndChannel(@Param("playerId") String playerId, @Param("channel") String channel);

    @Modifying
    @Query("update SessionJpaEntity session set session.renewedAt = :at where session.pod = :pod")
    void renew(@Param("pod") String pod, @Param("at") Instant at);
}
