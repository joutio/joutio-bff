package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.event.SessionOpened;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.event.types.DomainEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Les sessions STOMP ouvertes d'un joueur, sur tous ses appareils. La racine décide des faits de session et de canal ;
 * ce qu'ils changent pour la présence du joueur ou d'une salle (en ligne, premier/dernier abonnement) est une
 * conséquence calculée par l'application à partir de l'état avant/après.
 */
public final class PlayerSessions implements AggregateRoot<PlayerSessions, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final List<SessionEntity> sessions;

    private PlayerSessions(PlayerIdentifier id, List<SessionEntity> sessions) {
        this.id = Objects.requireNonNull(id, "id");
        this.sessions = new ArrayList<>(Objects.requireNonNull(sessions, "sessions"));
    }

    /** Un joueur sans session ouverte. */
    public static PlayerSessions empty(PlayerIdentifier id) {
        return new PlayerSessions(id, List.of());
    }

    /** Les sessions telles qu'enregistrées. */
    public static PlayerSessions restore(PlayerIdentifier id, List<SessionEntity> sessions) {
        return new PlayerSessions(id, sessions);
    }

    /** Ouvre une session ; une session déjà ouverte ne produit aucun fait. */
    public List<DomainEvent> open(SessionIdentifier sessionId) {
        Objects.requireNonNull(sessionId, "sessionId");
        if (find(sessionId).isPresent()) {
            return List.of();
        }
        sessions.add(new SessionEntity(sessionId));
        return List.of(new SessionOpened(id, sessionId));
    }

    /**
     * Abonne une session à un canal ; une session inconnue ou un canal déjà tenu par cette session ne produit aucun
     * fait.
     */
    public List<DomainEvent> subscribe(SessionIdentifier sessionId, SessionChannel channel) {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
        Optional<SessionEntity> session = find(sessionId);
        if (session.isEmpty() || session.get().holds(channel)) {
            return List.of();
        }
        session.get().subscribe(channel);
        return List.of(new ChannelSubscribed(id, sessionId, channel));
    }

    /**
     * Désabonne une session d'un canal ; une session inconnue ou un canal non tenu par cette session ne produit aucun
     * fait.
     */
    public List<DomainEvent> unsubscribe(SessionIdentifier sessionId, SessionChannel channel) {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(channel, "channel");
        Optional<SessionEntity> session = find(sessionId);
        if (session.isEmpty() || !session.get().unsubscribe(channel)) {
            return List.of();
        }
        return List.of(new ChannelUnsubscribed(id, sessionId, channel));
    }

    /** Ferme une session et libère ses canaux ; une session inconnue ne produit aucun fait. */
    public List<DomainEvent> close(SessionIdentifier sessionId) {
        Objects.requireNonNull(sessionId, "sessionId");
        Optional<SessionEntity> session = find(sessionId);
        if (session.isEmpty()) {
            return List.of();
        }
        SessionEntity closed = session.get();
        sessions.remove(closed);
        return List.of(new SessionClosed(id, closed.getId(), closed.channels()));
    }

    /** Le joueur a-t-il au moins une session ouverte ? */
    public boolean hasSessions() {
        return !sessions.isEmpty();
    }

    /** Le joueur tient-il ce canal dans au moins une de ses sessions ? */
    public boolean holds(SessionChannel channel) {
        Objects.requireNonNull(channel, "channel");
        return sessions.stream().anyMatch(session -> session.holds(channel));
    }

    /** Les canaux tenus par le joueur, toutes sessions confondues. */
    public Set<SessionChannel> channels() {
        return sessions.stream()
                .flatMap(session -> session.channels().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Les sessions ouvertes du joueur, en lecture seule. */
    public List<SessionEntity> sessions() {
        return List.copyOf(sessions);
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    private Optional<SessionEntity> find(SessionIdentifier sessionId) {
        return sessions.stream()
                .filter(session -> session.getId().equals(sessionId))
                .findFirst();
    }
}
