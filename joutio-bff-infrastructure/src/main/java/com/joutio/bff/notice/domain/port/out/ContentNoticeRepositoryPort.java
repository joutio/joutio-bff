package com.joutio.bff.notice.domain.port.out;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Stockage des notifications de contenu. */
@SecondaryPort
public interface ContentNoticeRepositoryPort {

    void save(ContentNoticeSnapshot notice);

    Optional<ContentNoticeSnapshot> findById(ContentNoticeIdentifier id);

    /** Notifications d'un statut ({@code null} : toutes), des plus récentes aux plus anciennes. */
    List<ContentNoticeSnapshot> findByStatus(@Nullable ContentNoticeStatus status, int page, int size);

    long countByStatus(ContentNoticeStatus status);
}
