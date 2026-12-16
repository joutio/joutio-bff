package com.joutio.bff.leaderboard.application.port.in;

import com.joutio.bff.leaderboard.domain.model.ReadTopicRankQuery;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le rang du lecteur dans le classement mondial depuis toujours d'un sujet ({@code topic-rank}). */
@PrimaryPort
public interface ReadTopicRankUseCase {

    /** Le rang, {@code null} si le lecteur ne figure pas au classement. */
    CompletableFuture<LeaderboardRank> rank(ReadTopicRankQuery query);
}
