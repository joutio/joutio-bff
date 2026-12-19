package com.joutio.bff.leaderboard.application.service;

import com.joutio.bff.leaderboard.application.port.in.ResolveLeaderboardScopeUseCase;
import com.joutio.bff.leaderboard.application.port.out.LeaderboardReadPort;
import com.joutio.bff.leaderboard.domain.model.LeaderboardScope;
import com.joutio.bff.leaderboard.domain.model.ReadTopicLeaderboardQuery;
import com.joutio.bff.leaderboard.domain.model.ReadTopicRankQuery;
import com.joutio.bff.leaderboard.domain.model.ResolveLeaderboardScopeQuery;
import com.joutio.bff.leaderboard.domain.model.TopicLeaderboardSelection;
import com.joutio.bff.leaderboard.domain.query.LeaderboardBoard;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TopicLeaderboardServiceTest {

    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");
    private static final PlayerIdentifier READER = new PlayerIdentifier("me");

    private final ResolveLeaderboardScopeUseCase scopes = mock(ResolveLeaderboardScopeUseCase.class);
    private final LeaderboardReadPort leaderboards = mock(LeaderboardReadPort.class);
    private final TopicLeaderboardService service = new TopicLeaderboardService(scopes, leaderboards);

    @Test
    void a_board_reads_the_page_and_the_rank_in_the_resolved_scope() {
        com.joutio.leaderboard.domain.model.LeaderboardScope world =
                com.joutio.leaderboard.domain.model.LeaderboardScope.world();
        LeaderboardPeriod period = LeaderboardPeriod.allTime();
        SearchResponse<LeaderboardEntry> page = new SearchResponse<>(List.of(), 1, 10, 0, 0, List.of(), true, true, true);
        LeaderboardRank rank = mock(LeaderboardRank.class);
        when(scopes.resolve(new ResolveLeaderboardScopeQuery(LeaderboardScope.WORLD, READER))).thenReturn(CompletableFuture.completedFuture(world));
        when(leaderboards.page(TOPIC, period, world, 1, 10)).thenReturn(CompletableFuture.completedFuture(page));
        when(leaderboards.rank(TOPIC, READER, period, world))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(rank)));

        LeaderboardBoard board = service.board(new ReadTopicLeaderboardQuery(
                new TopicLeaderboardSelection(TOPIC, period, LeaderboardScope.WORLD, 1, 10),
                READER)).join();

        assertThat(board.page()).isSameAs(page);
        assertThat(board.me()).isSameAs(rank);
    }

    @Test
    void a_reader_out_of_the_board_has_no_rank() {
        com.joutio.leaderboard.domain.model.LeaderboardScope world =
                com.joutio.leaderboard.domain.model.LeaderboardScope.world();
        when(leaderboards.rank(TOPIC, READER, LeaderboardPeriod.allTime(), world))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));

        assertThat(service.rank(new ReadTopicRankQuery(TOPIC, READER)).join()).isNull();
        verify(leaderboards).rank(TOPIC, READER, LeaderboardPeriod.allTime(), world);
    }
}
