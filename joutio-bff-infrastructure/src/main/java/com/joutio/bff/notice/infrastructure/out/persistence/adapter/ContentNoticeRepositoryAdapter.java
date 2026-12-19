package com.joutio.bff.notice.infrastructure.out.persistence.adapter;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import com.joutio.bff.notice.infrastructure.out.persistence.entity.ContentNoticeJpaEntity;
import com.joutio.bff.notice.infrastructure.out.persistence.mapper.ContentNoticeJpaEntityMapper;
import com.joutio.bff.notice.infrastructure.out.persistence.repository.ContentNoticeJpaRepository;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Les notifications de contenu en base ; la version JPA contrôle celle que la notification a été lue avec. */
@Repository
@SecondaryAdapter
public class ContentNoticeRepositoryAdapter implements ContentNotices {

    private final ContentNoticeJpaRepository repository;

    public ContentNoticeRepositoryAdapter(ContentNoticeJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(ContentNotice notice) {
        try {
            repository.saveAndFlush(ContentNoticeJpaEntityMapper.toEntity(notice));
        } catch (OptimisticLockingFailureException conflict) {
            throw BffError.AGGREGATE_VERSION_CONFLICT.problem().with("noticeId", notice.getId().toString());
        }
    }

    @Override
    public Optional<ContentNotice> findById(ContentNoticeIdentifier id) {
        return repository.findById(id.value()).map(ContentNoticeJpaEntityMapper::toAggregate);
    }

    @Override
    public List<ContentNotice> search(SearchContentNoticesQuery query) {
        Pageable pageable = PageRequest.of(query.page(), query.size());
        ContentNoticeStatus status = query.status();
        List<ContentNoticeJpaEntity> entities = status == null
                ? repository.findAllByOrderByReceivedAtDesc(pageable)
                : repository.findByStatusOrderByReceivedAtDesc(status, pageable);
        return entities.stream().map(ContentNoticeJpaEntityMapper::toAggregate).toList();
    }

    @Override
    public long countByStatus(ContentNoticeStatus status) {
        return repository.countByStatus(status);
    }
}
