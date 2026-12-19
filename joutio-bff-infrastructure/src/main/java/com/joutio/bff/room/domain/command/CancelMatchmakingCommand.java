package com.joutio.bff.room.domain.command;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** La recherche d'un joueur s'arrête, par départ constaté (dernier désabonnement du canal du ticket, session fermée). */
@Command
public record CancelMatchmakingCommand(MatchmakingIdentifier ticketId,
                                       PlayerIdentifier playerId,
                                       MatchmakingCancelReason reason,
                                       Instant cancelledAt) {
}
