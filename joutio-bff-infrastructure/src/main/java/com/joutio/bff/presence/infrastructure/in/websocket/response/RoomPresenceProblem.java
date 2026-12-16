package com.joutio.bff.presence.infrastructure.in.websocket.response;

import org.jspecify.annotations.Nullable;

/** {@code type}, {@code title}, {@code detail} d'un refus d'entrée, local ou remonté par le bus. */
public record RoomPresenceProblem(@Nullable String type, @Nullable String title, @Nullable String detail) {
}
