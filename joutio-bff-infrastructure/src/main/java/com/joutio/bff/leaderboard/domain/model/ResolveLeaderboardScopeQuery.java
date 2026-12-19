package com.joutio.bff.leaderboard.domain.model;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** La portée d'un classement choisie par un lecteur, à résoudre pour lui (ses abonnements, son pays). */
public record ResolveLeaderboardScopeQuery(LeaderboardScope scope, PlayerIdentifier readerId) implements ValueObject {
}
