package com.joutio.bff.moderation.domain.model;

/** Tri d'une file de signalements de questions. */
public enum QuestionReportSort {
    /** Le dernier signalement le plus récent d'abord. */
    RECENT_REPORT,
    /** Le plus de signalements ouverts d'abord. */
    MOST_REPORTS
}
