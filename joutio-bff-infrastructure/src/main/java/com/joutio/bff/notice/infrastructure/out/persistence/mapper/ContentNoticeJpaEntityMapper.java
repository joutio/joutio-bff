package com.joutio.bff.notice.infrastructure.out.persistence.mapper;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.infrastructure.out.persistence.entity.ContentNoticeJpaEntity;
import com.joutio.identity.domain.identifier.UserIdentifier;

/** Seule classe qui connaît à la fois la notification et son entité ; {@code toEntity} remplit tous les champs. */
public final class ContentNoticeJpaEntityMapper {

    private ContentNoticeJpaEntityMapper() {
    }

    public static ContentNoticeJpaEntity toEntity(ContentNotice notice) {
        ContentNoticeJpaEntity entity = new ContentNoticeJpaEntity();
        entity.setId(notice.getId().value());
        entity.setVersion(notice.version().orElse(null));
        entity.setStatus(notice.status());
        entity.setNotifierName(notice.notifier().name());
        entity.setNotifierEmail(notice.notifier().email());
        entity.setNotifierQuality(notice.notifier().quality());
        entity.setContentUrl(notice.content().url());
        entity.setCategory(notice.content().category());
        entity.setDescription(notice.claim().description());
        entity.setRightsEvidence(notice.claim().rightsEvidence());
        entity.setGoodFaith(true);
        UserIdentifier reporter = notice.reporter();
        if (reporter != null) {
            entity.setReporterUserId(reporter.value());
        }
        entity.setReceivedAt(notice.receivedAt());
        ContentNoticeDecision decision = notice.decision();
        if (decision != null) {
            entity.setDecidedAt(decision.decidedAt());
            entity.setDecidedBy(decision.decidedBy().value());
            entity.setDecision(decision.outcome());
            entity.setDecisionReason(decision.reason());
        }
        return entity;
    }

    public static ContentNotice toAggregate(ContentNoticeJpaEntity entity) {
        UserIdentifier reporter = null;
        if (entity.getReporterUserId() != null) {
            reporter = new UserIdentifier(entity.getReporterUserId());
        }
        ContentNoticeDecision decision = null;
        if (entity.getDecision() != null) {
            decision = new ContentNoticeDecision(entity.getDecision(),
                    entity.getDecisionReason(),
                    new UserIdentifier(entity.getDecidedBy()),
                    entity.getDecidedAt());
        }
        return ContentNotice.restore(new ContentNoticeIdentifier(entity.getId()),
                entity.getVersion(),
                new Notifier(entity.getNotifierName(), entity.getNotifierEmail(), entity.getNotifierQuality()),
                new NoticedContent(entity.getContentUrl(), entity.getCategory()),
                new ContentNoticeClaim(entity.getDescription(), entity.getRightsEvidence()),
                reporter,
                entity.getReceivedAt(),
                decision);
    }
}
