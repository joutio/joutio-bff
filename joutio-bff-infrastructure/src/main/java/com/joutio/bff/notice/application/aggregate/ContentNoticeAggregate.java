package com.joutio.bff.notice.application.aggregate;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Une notification de contenu illicite, reçue par le formulaire public puis décidée par la modération. Conservée avec
 * sa décision : preuve de la diligence de Joutio comme hébergeur. Son état est un {@link ContentNoticeSnapshot}.
 */
public final class ContentNoticeAggregate implements AggregateRoot<ContentNoticeAggregate, ContentNoticeIdentifier> {

    private final ContentNoticeIdentifier id;
    private final Notifier notifier;
    private final NoticedContent content;
    private final ContentNoticeClaim claim;
    private final @Nullable UserIdentifier reporter;
    private final Instant receivedAt;
    private @Nullable ContentNoticeDecision decision;

    private ContentNoticeAggregate(ContentNoticeSnapshot snapshot) {
        this.id = snapshot.id();
        this.notifier = snapshot.notifier();
        this.content = snapshot.content();
        this.claim = snapshot.claim();
        this.reporter = snapshot.reporter();
        this.receivedAt = snapshot.receivedAt();
        this.decision = snapshot.decision();
    }

    /** Reçoit une notification ; le notifiant doit attester de sa bonne foi. */
    public static ContentNoticeAggregate receive(SubmitContentNoticeCommand command, Instant at) {
        if (!command.goodFaith()) {
            throw BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED.problem();
        }
        ContentNoticeSnapshot received = new ContentNoticeSnapshot(ContentNoticeIdentifier.random(),
                command.notifier(),
                command.content(),
                command.claim(),
                command.reporter(),
                at,
                null);
        return new ContentNoticeAggregate(received);
    }

    /** Reprend une notification enregistrée. */
    public static ContentNoticeAggregate from(ContentNoticeSnapshot snapshot) {
        return new ContentNoticeAggregate(snapshot);
    }

    /** Enregistre la décision motivée de la modération ; une nouvelle décision remplace la précédente. */
    public void decide(DecideContentNoticeCommand command, Instant at) {
        this.decision = new ContentNoticeDecision(command.outcome(), command.reason(), command.decidedBy(), at);
    }

    public ContentNoticeSnapshot snapshot() {
        return new ContentNoticeSnapshot(id, notifier, content, claim, reporter, receivedAt, decision);
    }

    @Override
    public ContentNoticeIdentifier getId() {
        return id;
    }
}
