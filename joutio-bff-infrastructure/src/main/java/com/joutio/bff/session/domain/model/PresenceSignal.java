package com.joutio.bff.session.domain.model;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Un signal de présence à émettre vers player (en ligne, hors ligne) ou matchmaking (entrée, sortie d'une salle). */
public record PresenceSignal(PresenceChange change,
                             @Nullable RoomIdentifier roomId,
                             @Nullable RoomLeaveReason leaveReason) implements ValueObject {

    public PresenceSignal {
        Objects.requireNonNull(change, "change");
    }

    public static PresenceSignal online() {
        return new PresenceSignal(PresenceChange.ONLINE, null, null);
    }

    public static PresenceSignal offline() {
        return new PresenceSignal(PresenceChange.OFFLINE, null, null);
    }

    public static PresenceSignal roomEntered(RoomIdentifier roomId) {
        return new PresenceSignal(PresenceChange.ROOM_ENTERED, Objects.requireNonNull(roomId, "roomId"), null);
    }

    public static PresenceSignal roomLeft(RoomIdentifier roomId, RoomLeaveReason reason) {
        return new PresenceSignal(PresenceChange.ROOM_LEFT,
                Objects.requireNonNull(roomId, "roomId"),
                Objects.requireNonNull(reason, "reason"));
    }
}
