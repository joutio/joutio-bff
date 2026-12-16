package com.joutio.bff.notice.domain.model;

/** Suite donnée : contenu retiré (image, question), sujet fermé, ou notification rejetée. */
public enum ContentNoticeOutcome {
    IMAGE_REMOVED,
    QUESTION_REMOVED,
    TOPIC_CLOSED,
    REJECTED;

    /** Le statut d'une notification qui a reçu cette suite. */
    public ContentNoticeStatus status() {
        if (this == REJECTED) {
            return ContentNoticeStatus.REJECTED;
        }
        return ContentNoticeStatus.ACTIONED;
    }
}
