package com.joutio.bff.screen.matchmaking;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.matchmaking.domain.query.Matchmaking;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Ce qui bouge dans une recherche d'adversaire, poussé entier sur son canal à chaque changement. Assemblé du seul
 * record de matchmaking, sans autre lecture.
 *
 * @param deadlineAt fin de la recherche, tenue par matchmaking
 * @param opponentId l'adversaire trouvé, {@code null} avant l'appariement ; absent de l'écran lu, il le fait relire
 * @param roomId     la salle de l'appariement, {@code null} avant
 * @param version    séquence du dernier événement de la recherche
 */
public record MatchmakingState(MatchmakingStatus status,
                               Instant deadlineAt,
                               @Nullable String opponentId,
                               @Nullable String roomId,
                               long version) {

    public static MatchmakingState of(Matchmaking matchmaking) {
        return new MatchmakingState(matchmaking.status(), matchmaking.deadlineAt(), valueOf(matchmaking.opponentId()),
                valueOf(matchmaking.roomId()), matchmaking.version());
    }

    private static @Nullable String valueOf(@Nullable PlayerIdentifier playerId) {
        if (playerId == null) {
            return null;
        }
        return playerId.value();
    }

    private static @Nullable String valueOf(@Nullable RoomIdentifier roomId) {
        if (roomId == null) {
            return null;
        }
        return roomId.value();
    }
}
