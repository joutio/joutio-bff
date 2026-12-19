package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Résumer la file des notifications de contenu de la console. */
@PrimaryPort
public interface SummarizeContentNoticesUseCase {

    /** Le décompte des notifications en attente de décision. */
    ContentNoticeSummary summary();
}
