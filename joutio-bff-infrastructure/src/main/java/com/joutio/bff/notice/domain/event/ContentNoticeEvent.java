package com.joutio.bff.notice.domain.event;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Les événements d'une notification de contenu illicite. */
public sealed interface ContentNoticeEvent extends DomainEvent {

    ContentNoticeIdentifier noticeId();

    /** Une notification reçue, avec tout ce qu'elle déclare. */
    record ContentNoticeReceivedEvent(
            ContentNoticeIdentifier noticeId,
            Notifier notifier,
            NoticedContent content,
            ContentNoticeClaim claim,
            @Nullable UserIdentifier reporter,
            Instant receivedAt) implements ContentNoticeEvent {
    }

    /** La décision motivée de la modération, qui remplace la précédente. */
    record ContentNoticeDecidedEvent(
            ContentNoticeIdentifier noticeId,
            ContentNoticeDecision decision) implements ContentNoticeEvent {
    }
}
