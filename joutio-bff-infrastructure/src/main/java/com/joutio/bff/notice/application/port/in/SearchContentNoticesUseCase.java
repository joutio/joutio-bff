package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

/** Parcourir la file des notifications de contenu de la console. */
@PrimaryPort
public interface SearchContentNoticesUseCase {

    /** Une page de notifications, des plus récentes aux plus anciennes. */
    List<ContentNoticeEntry> search(SearchContentNoticesQuery query);
}
