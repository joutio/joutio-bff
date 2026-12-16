package com.joutio.bff.notice.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;

/** Décision motivée de la modération : sa suite, son motif, son auteur et sa date. */
public record ContentNoticeDecision(
        ContentNoticeOutcome outcome,
        String reason,
        UserIdentifier decidedBy,
        Instant decidedAt) implements ValueObject {

    public ContentNoticeDecision {
        ContentNoticeRules.present(outcome, "outcome");
        reason = ContentNoticeRules.required(reason, "reason");
        ContentNoticeRules.present(decidedBy, "decidedBy");
        ContentNoticeRules.present(decidedAt, "decidedAt");
    }
}
