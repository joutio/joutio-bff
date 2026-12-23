package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.notification.domain.event.NotificationEvent.NotificationCreatedEvent;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.identifier.TopicIdentifier;
import com.joutio.notification.domain.query.Notification;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Assemble les notifications d'un joueur : les profils des acteurs et les cartes des sujets, chacun en un lot, et la
 * langue du joueur pour les noms de sujet, en parallèle.
 */
@Component
public class NotificationItems {

    private final PlayerReads players;
    private final TopicReads topics;

    public NotificationItems(PlayerReads players, TopicReads topics) {
        this.players = players;
        this.topics = topics;
    }

    /** Les notifications de la boîte, dans leur ordre. */
    public CompletableFuture<List<NotificationItem>> of(UserIdentifier playerId, List<Notification> notifications) {
        return shown(playerId,
                notifications.stream().map(Notification::actorId),
                notifications.stream().map(Notification::topicId))
                .thenApply(shown -> notifications.stream()
                        .map(notification -> NotificationItem.of(notification, shown.actors(), shown.topics()))
                        .toList());
    }

    /** La notification tout juste créée, pour son toast. */
    public CompletableFuture<NotificationItem> created(UserIdentifier playerId, NotificationCreatedEvent created) {
        return shown(playerId, Stream.of(NotificationItem.actorOf(created)), Stream.of(created.topicId()))
                .thenApply(shown -> NotificationItem.created(created, shown.actors(), shown.topics()));
    }

    private CompletableFuture<Shown> shown(UserIdentifier playerId,
                                           Stream<@Nullable PlayerIdentifier> actorIds,
                                           Stream<@Nullable TopicIdentifier> topicIds) {
        List<String> actors = actorIds.filter(Objects::nonNull).map(PlayerIdentifier::value).distinct().toList();
        List<String> shownTopics = topicIds.filter(Objects::nonNull).map(TopicIdentifier::value).distinct().toList();
        CompletableFuture<List<PlayerProfile>> profiles = players.profiles(actors);
        CompletableFuture<List<TopicCard>> cards = topics.cardsByIds(shownTopics);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        return CompletableFuture.allOf(profiles, cards, settings).thenApply(_ -> new Shown(
                PlayerCard.byId(profiles.join()),
                TopicItem.byId(cards.join(), settings.join().language())));
    }

    /** Les acteurs et les sujets que les notifications montrent. */
    private record Shown(Map<String, PlayerCard> actors, Map<String, TopicItem> topics) {
    }
}
