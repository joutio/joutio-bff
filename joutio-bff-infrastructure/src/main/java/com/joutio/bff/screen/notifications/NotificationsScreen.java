package com.joutio.bff.screen.notifications;

import com.joutio.bff.screen.shared.NotificationItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

/**
 * Les Notifications : le nombre de non-lues et la page demandée de la boîte, la plus récente d'abord. Les sections
 * Aujourd'hui et Cette semaine restent au client (fuseau de l'appareil).
 */
public record NotificationsScreen(int unread, SearchResponse<NotificationItem> notifications) {
}
