package com.joutio.bff.notice.domain.model;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * L'état d'une notification de contenu illicite (LCEN art. 6-I-5, DSA art. 16) : ce que les ports enregistrent et
 * relisent. {@code reporter} : le joueur connecté qui a notifié depuis l'app ; {@code decision} : absente tant que la
 * modération n'a pas décidé.
 */
public record ContentNoticeSnapshot(
        ContentNoticeIdentifier id,
        Notifier notifier,
        NoticedContent content,
        ContentNoticeClaim claim,
        @Nullable UserIdentifier reporter,
        Instant receivedAt,
        @Nullable ContentNoticeDecision decision) implements ValueObject {

    public ContentNoticeSnapshot {
        ContentNoticeRules.present(id, "id");
        ContentNoticeRules.present(notifier, "notifier");
        ContentNoticeRules.present(content, "content");
        ContentNoticeRules.present(claim, "claim");
        ContentNoticeRules.present(receivedAt, "receivedAt");
    }

    public ContentNoticeStatus status() {
        if (decision == null) {
            return ContentNoticeStatus.RECEIVED;
        }
        return decision.outcome().status();
    }
}
