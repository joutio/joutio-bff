package com.joutio.bff.action.room;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

/** Réponse de {@code POST /api/rooms} : la salle créée, nommée par le BFF. */
public record RoomCreated(String roomId) {

    public static RoomCreated of(RoomIdentifier roomId) {
        return new RoomCreated(roomId.value());
    }
}
