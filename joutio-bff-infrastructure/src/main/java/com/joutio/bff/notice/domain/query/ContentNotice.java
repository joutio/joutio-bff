package com.joutio.bff.notice.domain.query;

import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/** Une notification de contenu, telle que la console la lit. */
@QueryModel
public record ContentNotice(
        UUID id,
        ContentNoticeStatus status,
        String notifierName,
        String notifierEmail,
        NotifierQuality notifierQuality,
        String contentUrl,
        ContentNoticeCategory category,
        String description,
        @Nullable String rightsEvidence,
        boolean goodFaith,
        @Nullable String reporterUserId,
        Instant receivedAt,
        @Nullable Instant decidedAt,
        @Nullable String decidedBy,
        @Nullable ContentNoticeOutcome decision,
        @Nullable String decisionReason) {

    public static ContentNotice of(ContentNoticeSnapshot notice) {
        ContentNoticeDecision decision = notice.decision();
        Instant decidedAt = null;
        String decidedBy = null;
        ContentNoticeOutcome outcome = null;
        String reason = null;
        if (decision != null) {
            decidedAt = decision.decidedAt();
            decidedBy = decision.decidedBy().value();
            outcome = decision.outcome();
            reason = decision.reason();
        }
        String reporter = null;
        UserIdentifier reporterId = notice.reporter();
        if (reporterId != null) {
            reporter = reporterId.value();
        }
        return new ContentNotice(notice.id().value(),
                notice.status(),
                notice.notifier().name(),
                notice.notifier().email(),
                notice.notifier().quality(),
                notice.content().url(),
                notice.content().category(),
                notice.claim().description(),
                notice.claim().rightsEvidence(),
                true,
                reporter,
                notice.receivedAt(),
                decidedAt,
                decidedBy,
                outcome,
                reason);
    }
}
