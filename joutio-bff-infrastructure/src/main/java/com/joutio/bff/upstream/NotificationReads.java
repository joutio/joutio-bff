package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.query.Notification;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.notification.domain.query.NotificationQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.concurrent.CompletableFuture;

/** La boîte de notifications et les préférences, telles que notification les sert. */
@Component
public class NotificationReads {

    private final QueryGateway queries;

    public NotificationReads(QueryGateway queries) {
        this.queries = queries;
    }

    /** La boîte du joueur (non lues), vide avant toute notification. */
    public CompletableFuture<NotificationInbox> inbox(UserIdentifier playerId) {
        return queries.query(new NotificationQuery.GetNotificationInboxQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(NotificationInbox.class));
    }

    /** Une page des notifications du joueur, filtrée et triée par {@code request} ; le destinataire est imposé. */
    public CompletableFuture<SearchResponse<Notification>> notifications(UserIdentifier playerId,
                                                                         SearchRequest request) {
        return queries.query(new NotificationQuery.SearchNotificationsQuery(playerOf(playerId), request),
                QueryResponseTypes.searchResponseOf(Notification.class));
    }

    /** Les préférences du joueur, toutes les catégories actives avant tout changement. */
    public CompletableFuture<NotificationPreferences> preferences(UserIdentifier playerId) {
        return queries.query(new NotificationQuery.GetNotificationPreferencesQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(NotificationPreferences.class));
    }

    /** La boîte du joueur à chaque changement, à partir de maintenant. */
    public Flux<NotificationInbox> watchInbox(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new NotificationQuery.GetNotificationInboxQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(NotificationInbox.class),
                QueryResponseTypes.instanceOf(NotificationInbox.class));
    }

    /** Les préférences du joueur à chaque changement, à partir de maintenant. */
    public Flux<NotificationPreferences> watchPreferences(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new NotificationQuery.WatchNotificationPreferencesQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(NotificationPreferences.class),
                QueryResponseTypes.instanceOf(NotificationPreferences.class));
    }

    /** Chaque notification créée pour le joueur, à partir de maintenant. */
    public Flux<NotificationCreatedEvent> watchCreated(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new NotificationQuery.WatchNotificationsQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(NotificationCreatedEvent.class),
                QueryResponseTypes.instanceOf(NotificationCreatedEvent.class));
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}
