package com.joutio.bff.leaderboard.application.port.in;

import com.joutio.bff.leaderboard.domain.model.ResolveLeaderboardScopeQuery;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Résoudre la portée d'un classement (monde, abonnements, pays) pour un lecteur. */
/** Résoudre la portée d'un classement pour son lecteur : ses abonnements, son pays. */
@PrimaryPort
public interface ResolveLeaderboardScopeUseCase {

    /** La portée telle que leaderboard l'attend, résolue depuis player. */
    CompletableFuture<LeaderboardScope> resolve(ResolveLeaderboardScopeQuery query);
}
