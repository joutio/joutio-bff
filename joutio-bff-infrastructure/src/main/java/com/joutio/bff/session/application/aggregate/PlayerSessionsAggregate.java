package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSession;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Les sessions STOMP ouvertes d'un joueur, sur tous les pods, chacune dans une portée : la connexion, ou une salle. La
 * première session d'une portée met le joueur en ligne (ou le fait entrer dans la salle), la dernière le met hors
 * ligne (ou l'en fait sortir) : chaque comportement rend les signaux de présence à émettre.
 */
public final class PlayerSessionsAggregate implements AggregateRoot<PlayerSessionsAggregate, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final List<PlayerSession> sessions;

    private PlayerSessionsAggregate(PlayerIdentifier id, List<PlayerSession> sessions) {
        this.id = id;
        this.sessions = new ArrayList<>(sessions);
    }

    public static PlayerSessionsAggregate from(PlayerSessionsSnapshot snapshot) {
        return new PlayerSessionsAggregate(snapshot.playerId(), snapshot.sessions());
    }

    /** Une connexion STOMP s'ouvre : en ligne à la première. */
    public List<PresenceSignal> open(SessionIdentifier sessionId, SessionInstance instance, Instant at) {
        PlayerSession session = new PlayerSession(sessionId, null, instance, at);
        return add(session, PresenceSignal.online());
    }

    /** Le canal de présence d'une salle s'ouvre : entrée à la première session dans la salle. */
    public List<PresenceSignal> enterRoom(SessionIdentifier sessionId,
                                          RoomIdentifier roomId,
                                          SessionInstance instance,
                                          Instant at) {
        PlayerSession session = new PlayerSession(sessionId, roomId, instance, at);
        return add(session, PresenceSignal.roomEntered(roomId));
    }

    /** Entrée refusée : la session ne compte plus dans la salle, sans sortie. */
    public void abandonRoom(SessionIdentifier sessionId, RoomIdentifier roomId) {
        sessions.removeIf(session -> session.in(sessionId, roomId));
    }

    /** Le canal de présence d'une salle se ferme (écran quitté) : sortie {@code LEFT} à la dernière session. */
    public List<PresenceSignal> leaveRoom(SessionIdentifier sessionId, RoomIdentifier roomId) {
        return remove(session -> session.in(sessionId, roomId), RoomLeaveReason.LEFT);
    }

    /** La connexion STOMP est partie : toutes ses portées se ferment, hors ligne. */
    public List<PresenceSignal> close(SessionIdentifier sessionId) {
        return remove(session -> session.sessionId().equals(sessionId), RoomLeaveReason.OFFLINE);
    }

    /** Les sessions non renouvelées depuis {@code before} (pod mort) se ferment, hors ligne. */
    public List<PresenceSignal> closeStale(Instant before) {
        return remove(session -> session.renewedBefore(before), RoomLeaveReason.OFFLINE);
    }

    /** Les sessions de ce pod non renouvelées depuis {@code before} se ferment, hors ligne. */
    public List<PresenceSignal> closeLeftBy(SessionInstance instance, Instant before) {
        Predicate<PlayerSession> leftByInstance = session -> session.instance().equals(instance)
                && session.renewedBefore(before);
        return remove(leftByInstance, RoomLeaveReason.OFFLINE);
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    public PlayerSessionsSnapshot snapshot() {
        return new PlayerSessionsSnapshot(id, sessions);
    }

    /** Compte la session, sauf si elle l'est déjà ; le signal part à la première de sa portée. */
    private List<PresenceSignal> add(PlayerSession session, PresenceSignal first) {
        boolean counted = sessions.stream().anyMatch(session::sameSlot);
        if (counted) {
            return List.of();
        }
        boolean firstOfScope = sessions.stream().noneMatch(session::sameScope);
        sessions.add(session);
        if (firstOfScope) {
            return List.of(first);
        }
        return List.of();
    }

    /** Retire les sessions ; chaque portée vidée émet sa sortie, une fois. */
    private List<PresenceSignal> remove(Predicate<PlayerSession> closing, RoomLeaveReason reason) {
        List<PlayerSession> closed = sessions.stream().filter(closing).toList();
        sessions.removeAll(closed);
        List<PresenceSignal> signals = new ArrayList<>();
        for (PlayerSession session : closed) {
            boolean lastOfScope = sessions.stream().noneMatch(session::sameScope);
            PresenceSignal signal = leftSignal(session, reason);
            if (lastOfScope && !signals.contains(signal)) {
                signals.add(signal);
            }
        }
        return signals;
    }

    private static PresenceSignal leftSignal(PlayerSession session, RoomLeaveReason reason) {
        RoomIdentifier roomId = session.roomId();
        if (roomId == null) {
            return PresenceSignal.offline();
        }
        return PresenceSignal.roomLeft(roomId, reason);
    }
}
