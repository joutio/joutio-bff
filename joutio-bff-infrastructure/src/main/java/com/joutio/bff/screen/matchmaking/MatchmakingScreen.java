package com.joutio.bff.screen.matchmaking;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * L'écran de la recherche d'adversaire : son sujet, l'adversaire trouvé, et son état ({@link MatchmakingState}),
 * ensuite poussé seul sur le canal de la recherche.
 *
 * @param opponent l'adversaire trouvé, {@code null} pendant la recherche
 */
public record MatchmakingScreen(String matchmakingId,
                                TopicItem topic,
                                @Nullable DuelPlayerCard opponent,
                                MatchmakingState state) {

    public static MatchmakingScreen of(Matchmaking matchmaking, TopicItem topic, Map<String, DuelPlayerCard> cards) {
        DuelPlayerCard opponent = null;
        if (matchmaking.opponentId() != null) {
            opponent = cards.get(matchmaking.opponentId().value());
        }
        return new MatchmakingScreen(matchmaking.matchmakingId().value(), topic, opponent,
                MatchmakingState.of(matchmaking));
    }

    /** L'adversaire à montrer, aucun pendant la recherche. */
    public static List<String> opponentIds(Matchmaking matchmaking) {
        if (matchmaking.opponentId() == null) {
            return List.of();
        }
        return List.of(matchmaking.opponentId().value());
    }

    /** Une recherche n'est montrée qu'à son joueur. */
    public static boolean shownTo(Matchmaking matchmaking, UserIdentifier readerId) {
        return matchmaking.playerId().value().equals(readerId.value());
    }
}
