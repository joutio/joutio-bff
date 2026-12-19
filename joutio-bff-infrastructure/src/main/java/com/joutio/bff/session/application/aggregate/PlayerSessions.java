package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.AbandonSessionsCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.CloseSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionDisconnectedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Les sessions STOMP d'un joueur, sur tous ses appareils et toutes les instances du BFF. La racine décide de chaque
 * commande ({@code handle}) sans muter : elle applique des événements, que seul {@code on} fait passer dans l'état, et
 * les garde pour la publication ({@link #pendingEvents()}). Une commande sans effet (session inconnue, abonnement déjà
 * connu, grâce non échue) ne produit aucun événement : des trames STOMP peuvent arriver après une fermeture.
 */
public final class PlayerSessions implements AggregateRoot<PlayerSessions, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final @Nullable Long version;
    private final List<SessionEntity> sessions;
    private final List<PlayerSessionsEvent> pendingEvents = new ArrayList<>();

    private PlayerSessions(PlayerIdentifier id, @Nullable Long version, List<SessionEntity> sessions) {
        this.id = id;
        this.version = version;
        this.sessions = new ArrayList<>(sessions);
    }

    /** Un joueur dont les sessions n'ont jamais été enregistrées. */
    public static PlayerSessions empty(PlayerIdentifier id) {
        return new PlayerSessions(id, null, List.of());
    }

    /** Les sessions telles qu'enregistrées, à la version lue. */
    public static PlayerSessions restore(PlayerIdentifier id, long version, List<SessionEntity> sessions) {
        return new PlayerSessions(id, version, sessions);
    }

    public void handle(OpenSessionCommand command) {
        if (find(command.sessionId()).isPresent()) {
            return;
        }
        apply(new SessionOpenedEvent(id, command.sessionId(), command.host(), command.openedAt(), sessions.size() + 1));
    }

    public void handle(SubscribeChannelCommand command) {
        Optional<SessionEntity> session = find(command.sessionId());
        if (session.isEmpty() || session.get().isDisconnected() || session.get().holds(command.subscriptionId())) {
            return;
        }
        apply(new ChannelSubscribedEvent(id, command.sessionId(), command.subscriptionId(), command.channel(), command.subscribedAt(), holds(command.channel())));
    }

    public void handle(UnsubscribeChannelCommand command) {
        find(command.sessionId())
                .flatMap(session -> session.channelOf(command.subscriptionId()))
                .ifPresent(channel -> apply(new ChannelUnsubscribedEvent(id, command.sessionId(),
                        command.subscriptionId(), channel, command.unsubscribedAt(), subscriptionsTo(channel) > 1)));
    }

    public void handle(DisconnectSessionCommand command) {
        Optional<SessionEntity> session = find(command.sessionId());
        if (session.isEmpty() || session.get().isDisconnected()) {
            return;
        }
        apply(new SessionDisconnectedEvent(id, command.sessionId(), command.disconnectedAt()));
    }

    public void handle(CloseSessionCommand command) {
        find(command.sessionId())
                .filter(session -> session.disconnectedAt()
                        .filter(disconnectedAt -> SessionRules.graceElapsed(disconnectedAt, command.at()))
                        .isPresent())
                .ifPresent(session -> close(session, command.at()));
    }

    public void handle(AbandonSessionsCommand command) {
        sessions.stream()
                .filter(session -> session.host().equals(command.host()))
                .toList()
                .forEach(session -> close(session, command.at()));
    }

    /** Une session du joueur tient-elle ce canal ? */
    public boolean holds(SessionChannel channel) {
        return subscriptionsTo(channel) > 0;
    }

    /** Ses sessions, en lecture seule. */
    public List<SessionEntity> sessions() {
        return List.copyOf(sessions);
    }

    /** La version lue, absente pour un joueur jamais enregistré. */
    public Optional<Long> version() {
        return Optional.ofNullable(version);
    }

    /** Les événements produits depuis le chargement, à publier une fois l'agrégat enregistré. */
    public List<PlayerSessionsEvent> pendingEvents() {
        return List.copyOf(pendingEvents);
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    private void close(SessionEntity session, Instant at) {
        Set<SessionChannel> released = session.channels().stream()
                .filter(channel -> subscriptionsTo(channel) == session.subscriptionsTo(channel))
                .collect(Collectors.toUnmodifiableSet());
        apply(new SessionClosedEvent(id, session.getId(), at, sessions.size() - 1, released));
    }

    private void apply(PlayerSessionsEvent event) {
        on(event);
        pendingEvents.add(event);
    }

    /** Seul endroit où l'état change : un cas par événement. */
    private void on(PlayerSessionsEvent event) {
        switch (event) {
            case SessionOpenedEvent opened -> sessions.add(SessionEntity.opened(opened.sessionId(), opened.host()));
            case ChannelSubscribedEvent subscribed ->
                    require(subscribed.sessionId()).subscribe(subscribed.subscriptionId(), subscribed.channel());
            case ChannelUnsubscribedEvent unsubscribed ->
                    require(unsubscribed.sessionId()).unsubscribe(unsubscribed.subscriptionId());
            case SessionDisconnectedEvent disconnected ->
                    require(disconnected.sessionId()).disconnect(disconnected.disconnectedAt());
            case SessionClosedEvent closed -> sessions.remove(require(closed.sessionId()));
        }
    }

    private long subscriptionsTo(SessionChannel channel) {
        return sessions.stream().mapToLong(session -> session.subscriptionsTo(channel)).sum();
    }

    private Optional<SessionEntity> find(SessionIdentifier sessionId) {
        return sessions.stream().filter(session -> session.getId().equals(sessionId)).findFirst();
    }

    /** La session d'un événement déjà décidé : elle existe, la décision l'a vérifié. */
    private SessionEntity require(SessionIdentifier sessionId) {
        return find(sessionId).orElseThrow();
    }
}
