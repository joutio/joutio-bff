package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Une salle non terminale d'un joueur, telle que les gardes de création la voient : sujet, origine, statut, initiateur
 * et invité nommé. L'échéance est tenue par matchmaking : aucune salle n'est filtrée ici sur l'heure.
 */
public record OpenRoom(RoomIdentifier roomId,
                       TopicIdentifier topicId,
                       RoomOrigin origin,
                       RoomStatus status,
                       @Nullable PlayerIdentifier initiatorId,
                       @Nullable PlayerIdentifier inviteeId) implements ValueObject {

    /** La salle servie par matchmaking. */
    public static OpenRoom of(Room room) {
        return new OpenRoom(
                room.roomId(),
                room.topicId(),
                room.origin(),
                room.status(),
                participant(room, RoomParticipantRole.INITIATOR),
                participant(room, RoomParticipantRole.INVITEE));
    }

    /** Un défi en attente de réponse ({@code INVITED}). */
    public boolean pendingInvitation() {
        return status == RoomStatus.INVITED;
    }

    /** Un salon de cette origine, ouvert par ce joueur et en attente d'adversaire ({@code WAITING_PLAYERS}). */
    public boolean waitingFrom(PlayerIdentifier playerId, RoomOrigin expectedOrigin) {
        return status == RoomStatus.WAITING_PLAYERS
                && origin == expectedOrigin
                && createdBy(playerId);
    }

    public boolean createdBy(PlayerIdentifier playerId) {
        return playerId.equals(initiatorId);
    }

    public boolean on(TopicIdentifier topic) {
        return topicId.equals(topic);
    }

    /** Vrai si la salle oppose exactement les deux joueurs, quel que soit le sens. */
    public boolean opposes(PlayerIdentifier playerId, PlayerIdentifier opponentId) {
        boolean forward = playerId.equals(initiatorId) && opponentId.equals(inviteeId);
        boolean backward = opponentId.equals(initiatorId) && playerId.equals(inviteeId);
        return forward || backward;
    }

    private static @Nullable PlayerIdentifier participant(Room room, RoomParticipantRole role) {
        for (RoomParticipant participant : room.participants()) {
            if (participant.role() == role) {
                return participant.playerId();
            }
        }
        return null;
    }
}
