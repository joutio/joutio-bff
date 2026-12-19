package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * La salle où un joueur entre, telle que matchmaking la sert (origine, initiateur, partie lancée), avec son sujet tel
 * que theme le sert.
 */
public record EnteredRoom(RoomIdentifier roomId,
                          PlayableTopic topic,
                          RoomOrigin origin,
                          @Nullable PlayerIdentifier initiatorId,
                          boolean gameStarted) implements ValueObject {

    public static EnteredRoom of(Room room, PlayableTopic topic) {
        PlayerIdentifier initiatorId = room.participants().stream()
                .filter(participant -> participant.role() == RoomParticipantRole.INITIATOR)
                .map(RoomParticipant::playerId)
                .findFirst()
                .orElse(null);
        return new EnteredRoom(room.roomId(), topic, room.origin(), initiatorId, room.gameId() != null);
    }

    /** Une partie déjà lancée se rejoint quel que soit l'état de son sujet ; sinon, le sujet doit être jouable. */
    public void requirePlayable() {
        if (!gameStarted) {
            topic.requirePlayable();
        }
    }

    /** Un salon partagé ouvert par un autre joueur que celui-ci. */
    public boolean sharedBySomeoneElse(PlayerIdentifier playerId) {
        return origin == RoomOrigin.SHARED && initiatorId != null && !initiatorId.equals(playerId);
    }
}
