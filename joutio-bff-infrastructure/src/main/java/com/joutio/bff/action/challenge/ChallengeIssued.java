package com.joutio.bff.action.challenge;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;

/** Réponse de {@code POST /api/challenges} : le défi lancé. */
public record ChallengeIssued(String challengeId) {

    public static ChallengeIssued of(ChallengeIdentifier challengeId) {
        return new ChallengeIssued(challengeId.value());
    }
}
