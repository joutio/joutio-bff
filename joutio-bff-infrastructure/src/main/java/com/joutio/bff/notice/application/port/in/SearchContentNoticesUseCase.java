package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Lire la file des notifications de la console. */
@PrimaryPort
public interface SearchContentNoticesUseCase {

    /** Notifications d'un statut ({@code null} : toutes), des plus récentes aux plus anciennes. */
    List<ContentNoticeEntry> search(@Nullable ContentNoticeStatus status, int page, int size);

    ContentNoticeSummary summary();
}
