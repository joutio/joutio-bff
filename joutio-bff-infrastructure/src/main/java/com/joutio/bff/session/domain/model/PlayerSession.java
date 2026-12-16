package com.joutio.bff.session.domain.model;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * Une session STOMP ouverte d'un joueur, dans une portée : la connexion ({@code roomId} absent) ou une salle. Une
 * session compte une fois pour la connexion, une fois par salle ; le pod qui la tient la renouvelle.
 */
public record PlayerSession(SessionIdentifier sessionId,
                            @Nullable RoomIdentifier roomId,
                            SessionInstance instance,
                            Instant renewedAt) implements ValueObject {

    public PlayerSession {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(renewedAt, "renewedAt");
    }

    /** La même portée : la connexion, ou la même salle. */
    public boolean sameScope(PlayerSession other) {
        return Objects.equals(roomId, other.roomId);
    }

    /** La même session dans la même portée. */
    public boolean sameSlot(PlayerSession other) {
        return sessionId.equals(other.sessionId) && sameScope(other);
    }

    /** Cette session STOMP dans cette salle. */
    public boolean in(SessionIdentifier session, RoomIdentifier room) {
        return sessionId.equals(session) && room.equals(roomId);
    }

    /** Non renouvelée depuis {@code before}. */
    public boolean renewedBefore(Instant before) {
        return renewedAt.isBefore(before);
    }
}
