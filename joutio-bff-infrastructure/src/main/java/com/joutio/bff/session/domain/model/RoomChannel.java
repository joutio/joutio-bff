package com.joutio.bff.session.domain.model;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

import java.util.Objects;

/** Le canal d'une salle : l'écran du salon d'une partie. */
public record RoomChannel(RoomIdentifier roomId) implements SessionChannel {

    public RoomChannel {
        Objects.requireNonNull(roomId, "roomId");
    }
}
