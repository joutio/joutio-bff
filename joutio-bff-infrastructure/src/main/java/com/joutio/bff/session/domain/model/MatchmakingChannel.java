package com.joutio.bff.session.domain.model;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;

import java.util.Objects;

/** Le canal d'une recherche d'adversaire : l'écran d'attente d'un ticket d'appariement. */
public record MatchmakingChannel(MatchmakingIdentifier ticketId) implements SessionChannel {

    public MatchmakingChannel {
        Objects.requireNonNull(ticketId, "ticketId");
    }
}
