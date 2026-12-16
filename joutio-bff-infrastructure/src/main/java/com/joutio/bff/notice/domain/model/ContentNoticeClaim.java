package com.joutio.bff.notice.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Ce que le notifiant reproche au contenu, et la preuve de ses droits s'il en a une. */
public record ContentNoticeClaim(String description, @Nullable String rightsEvidence) implements ValueObject {

    public ContentNoticeClaim {
        description = ContentNoticeRules.required(description, "description");
        rightsEvidence = ContentNoticeRules.optional(rightsEvidence);
    }
}
