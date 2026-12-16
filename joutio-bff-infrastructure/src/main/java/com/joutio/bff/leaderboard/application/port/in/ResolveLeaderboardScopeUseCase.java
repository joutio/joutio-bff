package com.joutio.bff.leaderboard.application.port.in;

import com.joutio.bff.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Résoudre la portée d'un classement (monde, abonnements, pays) pour un lecteur. */
@PrimaryPort
public interface ResolveLeaderboardScopeUseCase {

    /** La portée telle que leaderboard l'attend, résolue depuis player. */
    CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> resolve(LeaderboardScope scope,
                                                                                  PlayerIdentifier readerId);
}
