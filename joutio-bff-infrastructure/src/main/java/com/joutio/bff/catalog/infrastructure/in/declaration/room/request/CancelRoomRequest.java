package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code cancel-room} : l'initiateur annule sa salle. */
public record CancelRoomRequest(@NotBlank String roomId) {

    public RoomCommand.CancelRoomCommand toCommand(SessionPlayer player) {
        return new RoomCommand.CancelRoomCommand(
                new RoomIdentifier(roomId),
                new PlayerIdentifier(player.userId().value()),
                RoomCancelReason.PLAYER_CANCELLED,
                Instant.now());
    }
}
