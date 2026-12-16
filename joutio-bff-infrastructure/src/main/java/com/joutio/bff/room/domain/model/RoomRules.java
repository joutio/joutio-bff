package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;

/** Lecture d'une salle et de la progression d'un joueur pour préparer une commande de matchmaking. */
public final class RoomRules {

    /** L'Elo d'un joueur sans progression, pour l'appariement. */
    public static final Rating DEFAULT_RATING = new Rating(200);

    private RoomRules() {
    }

    /** L'initiateur de la salle, ou {@code null}. */
    public static @Nullable String initiatorOf(Room room) {
        for (RoomParticipant participant : room.participants()) {
            if (participant.role() == RoomParticipantRole.INITIATOR) {
                return participant.playerId().value();
            }
        }
        return null;
    }

    /** L'Elo du joueur pour matchmaking (jamais négatif), ou {@code null} sans progression. */
    public static @Nullable Rating rating(@Nullable DuelProgress progress) {
        if (progress == null) {
            return null;
        }
        return new Rating(Math.max(0, progress.rating().value()));
    }
}
