package com.joutio.bff.admin.user;

/** L'ordre de la file des joueurs signalés : le dernier signalement, ou le plus de signalements ouverts, d'abord. */
public enum UserReportSort {
    RECENT_REPORT,
    MOST_REPORTS
}
