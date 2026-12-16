package com.joutio.bff.notice.domain.query;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/** Une notification de contenu, telle que la console la lit (une ligne de sa file). */
@QueryModel
public record ContentNoticeEntry(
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

    /** La ligne d'une notification, depuis ses parties. */
    public static ContentNoticeEntry of(ContentNoticeIdentifier id,
                                        ContentNoticeStatus status,
                                        Notifier notifier,
                                        NoticedContent content,
                                        ContentNoticeClaim claim,
                                        @Nullable UserIdentifier reporterId,
                                        Instant receivedAt,
                                        @Nullable ContentNoticeDecision decision) {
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
        if (reporterId != null) {
            reporter = reporterId.value();
        }
        return new ContentNoticeEntry(id.value(),
                status,
                notifier.name(),
                notifier.email(),
                notifier.quality(),
                content.url(),
                content.category(),
                claim.description(),
                claim.rightsEvidence(),
                true,
                reporter,
                receivedAt,
                decidedAt,
                decidedBy,
                outcome,
                reason);
    }
}
