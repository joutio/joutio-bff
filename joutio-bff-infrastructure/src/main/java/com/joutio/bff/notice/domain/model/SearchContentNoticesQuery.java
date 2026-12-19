package com.joutio.bff.notice.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Une page de la file de la console : les notifications d'un statut ({@code null} : toutes). */
public record SearchContentNoticesQuery(@Nullable ContentNoticeStatus status, int page, int size)
        implements ValueObject {

    /** La page demandée, ramenée aux bornes de la file. */
    public static SearchContentNoticesQuery of(@Nullable ContentNoticeStatus status, int page, int size) {
        return new SearchContentNoticesQuery(status, Math.max(0, page),
                Math.clamp(size, 1, ContentNoticeRules.MAX_PAGE_SIZE));
    }
}
