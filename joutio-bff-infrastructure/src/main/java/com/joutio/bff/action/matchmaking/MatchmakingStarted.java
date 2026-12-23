package com.joutio.bff.action.matchmaking;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;

/** Réponse de {@code POST /api/matchmakings} : la recherche lancée, nommée par le BFF. */
public record MatchmakingStarted(String matchmakingId) {

    public static MatchmakingStarted of(MatchmakingIdentifier matchmakingId) {
        return new MatchmakingStarted(matchmakingId.value());
    }
}
