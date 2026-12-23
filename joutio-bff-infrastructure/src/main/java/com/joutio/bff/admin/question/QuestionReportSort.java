package com.joutio.bff.admin.question;

/** L'ordre de la file des questions signalées : le dernier signalement, ou le plus de signalements ouverts, d'abord. */
public enum QuestionReportSort {
    RECENT_REPORT,
    MOST_REPORTS
}
