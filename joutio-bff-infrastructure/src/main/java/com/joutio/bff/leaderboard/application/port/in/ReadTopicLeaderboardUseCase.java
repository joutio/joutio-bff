package com.joutio.bff.leaderboard.application.port.in;

import com.joutio.bff.leaderboard.domain.model.ReadTopicLeaderboardQuery;
import com.joutio.bff.leaderboard.domain.query.LeaderboardBoard;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire le classement d'un sujet ({@code topic-leaderboard}) : une page et le rang du lecteur. */
@PrimaryPort
public interface ReadTopicLeaderboardUseCase {

    /** La portée est résolue pour le lecteur, puis la page et son rang sont lus en parallèle. */
    CompletableFuture<LeaderboardBoard> board(ReadTopicLeaderboardQuery query);
}
