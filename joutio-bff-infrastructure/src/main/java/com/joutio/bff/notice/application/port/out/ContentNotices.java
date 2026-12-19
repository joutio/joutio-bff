package com.joutio.bff.notice.application.port.out;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Les notifications de contenu enregistrées. {@code save} contrôle la version que la notification a été restaurée avec
 * et rend un conflit en {@code BffError.AGGREGATE_VERSION_CONFLICT}.
 */
@SecondaryPort
public interface ContentNotices extends Repository<ContentNotice, ContentNoticeIdentifier> {

    void save(ContentNotice notice);

    Optional<ContentNotice> findById(ContentNoticeIdentifier id);

    /** Une page de notifications, des plus récentes aux plus anciennes. */
    List<ContentNotice> search(SearchContentNoticesQuery query);

    long countByStatus(ContentNoticeStatus status);
}
