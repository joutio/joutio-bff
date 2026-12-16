package com.joutio.bff.leaderboard.domain.query;

import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

/** Classement d'un sujet : une page et le rang du lecteur, lus chez leaderboard. */
@QueryModel
public record LeaderboardBoard(SearchResponse<LeaderboardEntry> page, @Nullable LeaderboardRank me) {
}
