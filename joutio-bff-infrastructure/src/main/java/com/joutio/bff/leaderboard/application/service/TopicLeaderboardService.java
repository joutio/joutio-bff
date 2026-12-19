package com.joutio.bff.leaderboard.application.service;

import com.joutio.bff.leaderboard.application.port.in.ReadTopicLeaderboardUseCase;
import com.joutio.bff.leaderboard.application.port.in.ReadTopicRankUseCase;
import com.joutio.bff.leaderboard.application.port.in.ResolveLeaderboardScopeUseCase;
import com.joutio.bff.leaderboard.application.port.out.LeaderboardReadPort;
import com.joutio.bff.leaderboard.domain.model.ReadTopicLeaderboardQuery;
import com.joutio.bff.leaderboard.domain.model.ReadTopicRankQuery;
import com.joutio.bff.leaderboard.domain.model.ResolveLeaderboardScopeQuery;
import com.joutio.bff.leaderboard.domain.model.TopicLeaderboardSelection;
import com.joutio.bff.leaderboard.domain.query.LeaderboardBoard;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.ddd.annotation.Service;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Le classement d'un sujet pour un lecteur : la portée résolue depuis player ({@link ResolveLeaderboardScopeUseCase}),
 * puis la page et le rang du lecteur, lus en parallèle chez leaderboard.
 */
@Service
public class TopicLeaderboardService implements ReadTopicLeaderboardUseCase, ReadTopicRankUseCase {

    private final ResolveLeaderboardScopeUseCase scopes;
    private final LeaderboardReadPort leaderboards;

    public TopicLeaderboardService(ResolveLeaderboardScopeUseCase scopes, LeaderboardReadPort leaderboards) {
        this.scopes = scopes;
        this.leaderboards = leaderboards;
    }

    @Override
    public CompletableFuture<LeaderboardBoard> board(ReadTopicLeaderboardQuery query) {
        TopicLeaderboardSelection selection = query.selection();
        PlayerIdentifier readerId = query.readerId();
        return scopes.resolve(new ResolveLeaderboardScopeQuery(selection.scope(), readerId)).thenCompose(scope -> {
            CompletableFuture<SearchResponse<LeaderboardEntry>> page = leaderboards.page(
                    selection.topicId(),
                    selection.period(),
                    scope,
                    selection.page(),
                    selection.size());
            CompletableFuture<Optional<LeaderboardRank>> me = leaderboards.rank(
                    selection.topicId(),
                    readerId,
                    selection.period(),
                    scope);
            return page.thenCombine(me, (entries, rank) -> new LeaderboardBoard(entries, rank.orElse(null)));
        });
    }

    @Override
    public CompletableFuture<LeaderboardRank> rank(ReadTopicRankQuery query) {
        return leaderboards.rank(
                        query.topicId(),
                        query.readerId(),
                        LeaderboardPeriod.allTime(),
                        LeaderboardScope.world())
                .thenApply(rank -> rank.orElse(null));
    }
}
