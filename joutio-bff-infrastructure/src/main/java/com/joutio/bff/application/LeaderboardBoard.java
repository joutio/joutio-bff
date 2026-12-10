package com.joutio.bff.application;

import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;

/** Classement d'un sujet : une page et le rang du lecteur, lus chez leaderboard. */
public record LeaderboardBoard(SearchResponse<LeaderboardEntry> page, @Nullable LeaderboardRank me) {
}
