package com.joutio.bff.leaderboard.application.port.out;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Les classements par sujet, tels que leaderboard les sert, dans une portée déjà résolue. */
@SecondaryPort
public interface LeaderboardReadPort {

    /** Une page du classement. */
    CompletableFuture<SearchResponse<LeaderboardEntry>> page(TopicIdentifier topicId,
                                                             LeaderboardPeriod period,
                                                             LeaderboardScope scope,
                                                             int page,
                                                             int size);

    /** Le rang du joueur, vide s'il ne figure pas au classement. */
    CompletableFuture<Optional<LeaderboardRank>> rank(TopicIdentifier topicId,
                                                      PlayerIdentifier playerId,
                                                      LeaderboardPeriod period,
                                                      LeaderboardScope scope);
}
