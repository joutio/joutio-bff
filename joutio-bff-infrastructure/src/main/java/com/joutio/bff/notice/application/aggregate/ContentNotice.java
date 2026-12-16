package com.joutio.bff.notice.application.aggregate;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Une notification de contenu illicite (LCEN art. 6-I-5, DSA art. 16), reçue par le formulaire public puis décidée par
 * la modération. Conservée avec sa décision : preuve de la diligence de Joutio comme hébergeur. {@code reporter} : le
 * joueur connecté qui a notifié depuis l'app ; {@code decision} : absente tant que la modération n'a pas décidé.
 */
public final class ContentNotice implements AggregateRoot<ContentNotice, ContentNoticeIdentifier> {

    private final ContentNoticeIdentifier id;
    private final Notifier notifier;
    private final NoticedContent content;
    private final ContentNoticeClaim claim;
    private final @Nullable UserIdentifier reporter;
    private final Instant receivedAt;
    private @Nullable ContentNoticeDecision decision;

    private ContentNotice(ContentNoticeIdentifier id,
                          Notifier notifier,
                          NoticedContent content,
                          ContentNoticeClaim claim,
                          @Nullable UserIdentifier reporter,
                          Instant receivedAt,
                          @Nullable ContentNoticeDecision decision) {
        this.id = id;
        this.notifier = notifier;
        this.content = content;
        this.claim = claim;
        this.reporter = reporter;
        this.receivedAt = receivedAt;
        this.decision = decision;
    }

    /** Reçoit une notification ; le notifiant doit attester de sa bonne foi. */
    public static ContentNotice receive(SubmitContentNoticeCommand command, Instant at) {
        if (!command.goodFaith()) {
            throw BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED.problem();
        }
        return new ContentNotice(ContentNoticeIdentifier.random(),
                command.notifier(),
                command.content(),
                command.claim(),
                command.reporter(),
                at,
                null);
    }

    /** La notification telle qu'enregistrée. */
    public static ContentNotice restore(ContentNoticeIdentifier id,
                                        Notifier notifier,
                                        NoticedContent content,
                                        ContentNoticeClaim claim,
                                        @Nullable UserIdentifier reporter,
                                        Instant receivedAt,
                                        @Nullable ContentNoticeDecision decision) {
        return new ContentNotice(id, notifier, content, claim, reporter, receivedAt, decision);
    }

    /** Enregistre la décision motivée de la modération ; une nouvelle décision remplace la précédente. */
    public void decide(DecideContentNoticeCommand command, Instant at) {
        this.decision = new ContentNoticeDecision(command.outcome(), command.reason(), command.decidedBy(), at);
    }

    /** Reçue tant qu'aucune décision n'est prise, puis le statut que la décision donne. */
    public ContentNoticeStatus status() {
        if (decision == null) {
            return ContentNoticeStatus.RECEIVED;
        }
        return decision.outcome().status();
    }

    @Override
    public ContentNoticeIdentifier getId() {
        return id;
    }

    public Notifier notifier() {
        return notifier;
    }

    public NoticedContent content() {
        return content;
    }

    public ContentNoticeClaim claim() {
        return claim;
    }

    public @Nullable UserIdentifier reporter() {
        return reporter;
    }

    public Instant receivedAt() {
        return receivedAt;
    }

    public @Nullable ContentNoticeDecision decision() {
        return decision;
    }
}
