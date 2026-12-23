package com.joutio.bff.screen.room;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.query.Room;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * L'écran d'un salon : ce qui ne bouge pas (origine, sujet, joueurs, niveau du bot) et son état ({@link RoomState}),
 * ensuite poussé seul sur le canal du salon. Une place dont le joueur n'est pas dans {@code players} (le premier venu
 * d'un salon partagé) fait relire l'écran.
 *
 * @param players       les joueurs assis, l'initiateur d'abord ; un joueur sans profil encore écrit est absent
 * @param botDifficulty niveau du bot d'un entraînement
 */
public record RoomScreen(String roomId,
                         RoomOrigin origin,
                         TopicItem topic,
                         List<DuelPlayerCard> players,
                         @Nullable BotDifficulty botDifficulty,
                         RoomState state) {

    public static RoomScreen of(Room room, TopicItem topic, Map<String, DuelPlayerCard> cards) {
        List<DuelPlayerCard> players = room.participants().stream()
                .map(participant -> cards.get(participant.playerId().value()))
                .filter(Objects::nonNull)
                .toList();
        return new RoomScreen(room.roomId().value(), room.origin(), topic, players, room.botDifficulty(),
                RoomState.of(room));
    }

    /** Les joueurs assis dans la salle. */
    public static List<String> playerIds(Room room) {
        return room.participants().stream().map(participant -> participant.playerId().value()).toList();
    }

    /** Le bot d'un entraînement : l'invité d'une salle {@code BOT}. */
    public static Set<String> botIds(Room room) {
        if (room.origin() != RoomOrigin.BOT) {
            return Set.of();
        }
        return room.participants().stream()
                .filter(participant -> participant.role() == RoomParticipantRole.INVITEE)
                .map(participant -> participant.playerId().value())
                .collect(Collectors.toUnmodifiableSet());
    }
}
