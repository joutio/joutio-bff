package com.joutio.bff.notice.infrastructure.out.persistence.adapter;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.infrastructure.out.persistence.entity.ContentNoticeJpaEntity;
import com.joutio.bff.notice.infrastructure.out.persistence.mapper.ContentNoticeJpaEntityMapper;
import com.joutio.bff.notice.infrastructure.out.persistence.repository.ContentNoticeJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Adaptateur JPA des notifications de contenu. */
@Repository
@SecondaryAdapter
public class ContentNoticeRepositoryAdapter implements ContentNotices {

    private final ContentNoticeJpaRepository repository;

    public ContentNoticeRepositoryAdapter(ContentNoticeJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(ContentNotice notice) {
        repository.save(ContentNoticeJpaEntityMapper.toEntity(notice));
    }

    @Override
    public Optional<ContentNotice> findById(ContentNoticeIdentifier id) {
        return repository.findById(id.value()).map(ContentNoticeJpaEntityMapper::toAggregate);
    }

    @Override
    public List<ContentNotice> findByStatus(@Nullable ContentNoticeStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        List<ContentNoticeJpaEntity> entities;
        if (status == null) {
            entities = repository.findAllByOrderByReceivedAtDesc(pageable);
        } else {
            entities = repository.findByStatusOrderByReceivedAtDesc(status, pageable);
        }
        return entities.stream().map(ContentNoticeJpaEntityMapper::toAggregate).toList();
    }

    @Override
    public long countByStatus(ContentNoticeStatus status) {
        return repository.countByStatus(status);
    }
}
