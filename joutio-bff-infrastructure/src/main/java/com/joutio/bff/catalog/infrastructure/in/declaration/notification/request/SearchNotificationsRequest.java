package com.joutio.bff.catalog.infrastructure.in.declaration.notification.request;

import com.joutio.bff.catalog.domain.model.NotificationSearchRules;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.query.NotificationQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code notifications} : une page de la boîte, les non-lues seulement sur demande. */
public record SearchNotificationsRequest(@Nullable Boolean unread,
                                         @Nullable @Min(0) Integer page,
                                         @Nullable @Min(1) @Max(100) Integer size) {

    /** La plus récente d'abord. */
    public NotificationQuery.SearchNotificationsQuery toQuery(SessionPlayer player) {
        return new NotificationQuery.SearchNotificationsQuery(
                new PlayerIdentifier(player.userId().value()),
                NotificationSearchRules.inbox(unread, page, size));
    }
}
