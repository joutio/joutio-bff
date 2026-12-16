package com.joutio.bff.leaderboard.infrastructure.config;

import com.joutio.bff.leaderboard.application.service.LeaderboardScopeService;
import com.joutio.bff.leaderboard.application.service.TopicLeaderboardService;
import com.joutio.bff.leaderboard.domain.port.in.ResolveLeaderboardScopeUseCase;
import com.joutio.bff.leaderboard.domain.port.out.LeaderboardReadPort;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte leaderboard : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class LeaderboardConfiguration {

    @Bean
    public LeaderboardScopeService leaderboardScopeService(PlayerProfilePort players) {
        return new LeaderboardScopeService(players);
    }

    @Bean
    public TopicLeaderboardService topicLeaderboardService(
            ResolveLeaderboardScopeUseCase scopes,
            LeaderboardReadPort leaderboards) {
        return new TopicLeaderboardService(scopes, leaderboards);
    }
}
