package com.joutio.bff.notice.application.aggregate;

import com.joutio.bff.notice.domain.command.ContentNoticeCommand.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.ContentNoticeCommand.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeDecidedEvent;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeReceivedEvent;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Une notification de contenu illicite (LCEN art. 6-I-5, DSA art. 16), reçue par le formulaire public puis décidée par
 * la modération. Conservée avec sa décision : preuve de la diligence de Joutio comme hébergeur. {@code reporter} : le
 * joueur connecté qui a notifié depuis l'app ; {@code decision} : absente tant que la modération n'a pas décidé. Le
 * contenu de la notification est posé par l'événement de réception.
 */
public final class ContentNotice implements AggregateRoot<ContentNotice, ContentNoticeIdentifier> {

    private final ContentNoticeIdentifier id;
    private final @Nullable Long version;
    private Notifier notifier;
    private NoticedContent content;
    private ContentNoticeClaim claim;
    private @Nullable UserIdentifier reporter;
    private Instant receivedAt;
    private @Nullable ContentNoticeDecision decision;
    private final List<ContentNoticeEvent> pendingEvents = new ArrayList<>();

    /** Une notification pas encore reçue : son événement de réception en pose le contenu. */
    private ContentNotice(ContentNoticeIdentifier id, @Nullable Long version) {
        this.id = id;
        this.version = version;
    }

    private ContentNotice(ContentNoticeIdentifier id,
                          @Nullable Long version,
                          Notifier notifier,
                          NoticedContent content,
                          ContentNoticeClaim claim,
                          @Nullable UserIdentifier reporter,
                          Instant receivedAt,
                          @Nullable ContentNoticeDecision decision) {
        this.id = id;
        this.version = version;
        this.notifier = notifier;
        this.content = content;
        this.claim = claim;
        this.reporter = reporter;
        this.receivedAt = receivedAt;
        this.decision = decision;
    }

    /** Reçoit une notification ; le notifiant doit attester de sa bonne foi. */
    public static ContentNotice receive(SubmitContentNoticeCommand command) {
        if (!command.goodFaith()) {
            throw BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED.problem();
        }
        ContentNoticeReceivedEvent received = new ContentNoticeReceivedEvent(command.noticeId(),
                command.notifier(),
                command.content(),
                command.claim(),
                command.reporter(),
                command.receivedAt());
        ContentNotice notice = new ContentNotice(command.noticeId(), null);
        notice.apply(received);
        return notice;
    }

    /** La notification telle qu'enregistrée, à la version lue. */
    public static ContentNotice restore(ContentNoticeIdentifier id,
                                        long version,
                                        Notifier notifier,
                                        NoticedContent content,
                                        ContentNoticeClaim claim,
                                        @Nullable UserIdentifier reporter,
                                        Instant receivedAt,
                                        @Nullable ContentNoticeDecision decision) {
        return new ContentNotice(id, version, notifier, content, claim, reporter, receivedAt, decision);
    }

    /** La décision motivée de la modération ; une nouvelle décision remplace la précédente. */
    public void handle(DecideContentNoticeCommand command) {
        apply(new ContentNoticeDecidedEvent(id, new ContentNoticeDecision(command.outcome(), command.reason(),
                command.decidedBy(), command.decidedAt())));
    }

    private void apply(ContentNoticeEvent event) {
        on(event);
        pendingEvents.add(event);
    }

    /** Seul endroit où l'état change : un cas par événement. */
    private void on(ContentNoticeEvent event) {
        switch (event) {
            case ContentNoticeReceivedEvent received -> {
                notifier = received.notifier();
                content = received.content();
                claim = received.claim();
                reporter = received.reporter();
                receivedAt = received.receivedAt();
            }
            case ContentNoticeDecidedEvent decided -> decision = decided.decision();
        }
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

    public Optional<Long> version() {
        return Optional.ofNullable(version);
    }

    public List<ContentNoticeEvent> pendingEvents() {
        return List.copyOf(pendingEvents);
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
