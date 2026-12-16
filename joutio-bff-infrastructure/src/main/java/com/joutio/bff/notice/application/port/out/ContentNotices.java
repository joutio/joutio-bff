package com.joutio.bff.notice.application.port.out;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Les notifications de contenu enregistrées (table {@code content_notice}). */
@SecondaryPort
public interface ContentNotices extends Repository<ContentNotice, ContentNoticeIdentifier> {

    void save(ContentNotice notice);

    Optional<ContentNotice> findById(ContentNoticeIdentifier id);

    /** Notifications d'un statut ({@code null} : toutes), des plus récentes aux plus anciennes. */
    List<ContentNotice> findByStatus(@Nullable ContentNoticeStatus status, int page, int size);

    long countByStatus(ContentNoticeStatus status);
}
