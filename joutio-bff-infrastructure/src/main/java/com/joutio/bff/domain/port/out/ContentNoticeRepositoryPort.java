package com.joutio.bff.domain.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import com.joutio.bff.domain.model.ContentNotice;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stockage des notifications de contenu (table {@code content_notice}). */
@SecondaryPort
public interface ContentNoticeRepositoryPort {

    ContentNotice save(ContentNotice notice);

    Optional<ContentNotice> findById(UUID id);

    /** Notifications d'un statut ({@code null} : toutes), des plus récentes aux plus anciennes. */
    List<ContentNotice> findByStatus(ContentNotice.ContentNoticeStatus status, int page, int size);

    long countByStatus(ContentNotice.ContentNoticeStatus status);
}
