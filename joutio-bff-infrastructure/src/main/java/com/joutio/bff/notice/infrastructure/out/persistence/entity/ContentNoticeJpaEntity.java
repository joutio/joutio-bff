package com.joutio.bff.notice.infrastructure.out.persistence.entity;

import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Notification de contenu illicite (table {@code content_notice}). */
@Entity
@Table(name = "content_notice")
@Getter
@Setter
@NoArgsConstructor
public class ContentNoticeJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    /** Version optimiste ; {@code null} pour une notification jamais enregistrée. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ContentNoticeStatus status;
    @Column(name = "notifier_name", nullable = false, length = 160)
    private String notifierName;
    @Column(name = "notifier_email", nullable = false, length = 254)
    private String notifierEmail;
    @Enumerated(EnumType.STRING)
    @Column(name = "notifier_quality", nullable = false, length = 16)
    private NotifierQuality notifierQuality;
    @Column(name = "content_url", nullable = false, length = 1024)
    private String contentUrl;
    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    private ContentNoticeCategory category;
    @Column(name = "description", nullable = false, length = 4000)
    private String description;
    @Column(name = "rights_evidence", length = 2000)
    private String rightsEvidence;
    @Column(name = "good_faith", nullable = false)
    private boolean goodFaith;
    @Column(name = "reporter_user_id", length = 64)
    private String reporterUserId;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
    @Column(name = "decided_at")
    private Instant decidedAt;
    @Column(name = "decided_by", length = 64)
    private String decidedBy;
    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 32)
    private ContentNoticeOutcome decision;
    @Column(name = "decision_reason", length = 1000)
    private String decisionReason;
}
