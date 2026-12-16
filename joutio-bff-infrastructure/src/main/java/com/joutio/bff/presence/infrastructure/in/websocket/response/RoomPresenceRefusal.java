package com.joutio.bff.presence.infrastructure.in.websocket.response;

/** Refus d'entrée dans un salon, poussé au joueur sur {@code /user/queue/room-presence}. */
public record RoomPresenceRefusal(String roomId, RoomPresenceProblem problem) {
}
