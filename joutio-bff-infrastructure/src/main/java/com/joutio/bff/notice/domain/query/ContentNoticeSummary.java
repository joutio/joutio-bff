package com.joutio.bff.notice.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

/** Le compte des notifications en attente d'une décision (badge de la console). */
@QueryModel
public record ContentNoticeSummary(long received) {
}
