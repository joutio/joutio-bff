package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code remind-room}. */
public record RemindRoomRequest(@NotBlank String roomId) {

    public RoomCommand.RemindRoomCommand toCommand(SessionPlayer player) {
        return new RoomCommand.RemindRoomCommand(
                new RoomIdentifier(roomId),
                new PlayerIdentifier(player.userId().value()),
                Instant.now());
    }
}
