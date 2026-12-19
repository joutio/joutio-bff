package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.model.ReadContentNoticeQuery;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Lire une notification de la file de la console. */
@PrimaryPort
public interface ReadContentNoticeUseCase {

    /** La notification ; absente : {@code 404}. */
    ContentNoticeEntry read(ReadContentNoticeQuery query);
}
