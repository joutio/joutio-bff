package com.joutio.bff.notice.infrastructure.out.persistence.repository;

import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.infrastructure.out.persistence.entity.ContentNoticeJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContentNoticeJpaRepository extends JpaRepository<ContentNoticeJpaEntity, UUID> {

    List<ContentNoticeJpaEntity> findByStatusOrderByReceivedAtDesc(ContentNoticeStatus status, Pageable pageable);

    List<ContentNoticeJpaEntity> findAllByOrderByReceivedAtDesc(Pageable pageable);

    long countByStatus(ContentNoticeStatus status);
}
