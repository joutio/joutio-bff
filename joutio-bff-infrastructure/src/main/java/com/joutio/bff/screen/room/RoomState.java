package com.joutio.bff.screen.room;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Ce qui bouge dans un salon, poussé entier sur son canal à chaque changement : statut, échéance de l'étape, places,
 * partie créée, motif d'échec. Assemblé du seul record de matchmaking, sans autre lecture.
 *
 * @param expiresAt     échéance de l'étape en cours, tenue par matchmaking
 * @param places        les participants, l'initiateur d'abord
 * @param gameId        la partie créée par la préparation, {@code null} avant
 * @param failureReason motif d'un échec ({@code FAILED})
 * @param version       séquence du dernier événement de la salle : une valeur plus ancienne que celle affichée est
 *                      ignorée
 */
public record RoomState(RoomStatus status,
                        Instant expiresAt,
                        List<Place> places,
                        @Nullable String gameId,
                        @Nullable RoomFailureReason failureReason,
                        long version) {

    /**
     * Une place du salon.
     *
     * @param remindableAt prochain appel de l'absent possible par ce joueur, {@code null} sans appel récent
     */
    public record Place(String playerId, RoomParticipantRole role, boolean present, @Nullable Instant remindableAt) {
    }

    public static RoomState of(Room room) {
        return new RoomState(
                room.status(),
                room.expiresAt(),
                room.participants().stream().map(RoomState::placeOf).toList(),
                valueOf(room.gameId()),
                room.failureReason(),
                room.version());
    }

    private static Place placeOf(RoomParticipant participant) {
        return new Place(participant.playerId().value(), participant.role(), participant.present(),
                participant.remindableAt());
    }

    private static @Nullable String valueOf(@Nullable GameIdentifier gameId) {
        if (gameId == null) {
            return null;
        }
        return gameId.value();
    }
}
