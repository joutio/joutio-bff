package com.joutio.bff.catalog.infrastructure.in.declaration.room.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code decline-room-invitation}. */
public record DeclineRoomInvitationRequest(@NotBlank String roomId) {

    public RoomCommand.DeclineRoomInvitationCommand toCommand(SessionPlayer player) {
        return new RoomCommand.DeclineRoomInvitationCommand(
                new RoomIdentifier(roomId),
                new PlayerIdentifier(player.userId().value()),
                Instant.now());
    }
}
