package com.joutio.bff.notice.domain.port.in;

import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.query.ContentNotice;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Lire la file des notifications de la console. */
@PrimaryPort
public interface SearchContentNoticesUseCase {

    /** Notifications d'un statut ({@code null} : toutes), des plus récentes aux plus anciennes. */
    List<ContentNotice> search(@Nullable ContentNoticeStatus status, int page, int size);

    ContentNoticeSummary summary();
}
