package com.joutio.bff.room.infrastructure.config;

import com.joutio.bff.player.domain.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.player.domain.port.out.ProgressionPort;
import com.joutio.bff.room.application.service.MatchmakingService;
import com.joutio.bff.room.application.service.RoomPreparationService;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.port.out.DuelistPort;
import com.joutio.bff.room.domain.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.domain.port.out.RoomReadPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte room : limites de duels ({@code joutio.duel.limits.*}, lues par l'état du duelliste) et services
 * d'application, sans annotation Spring, déclarés en beans.
 */
@Configuration
@EnableConfigurationProperties(DuelLimitsProperties.class)
public class RoomConfiguration {

    @Bean
    public DuelLimits duelLimits(DuelLimitsProperties properties) {
        return properties.limits();
    }

    @Bean
    public MatchmakingService matchmakingService(
            DuelistPort duelists,
            RoomReadPort roomReads,
            MatchmakingCommandPort matchmaking) {
        return new MatchmakingService(
                duelists,
                roomReads,
                matchmaking);
    }

    @Bean
    public RoomPreparationService roomPreparationService(
            DuelistPort duelists,
            PlayerProfilePort players,
            ProgressionPort progressions,
            RoomReadPort roomReads,
            MatchmakingCommandPort matchmaking,
            CheckPlayerBlockUseCase blocks) {
        return new RoomPreparationService(
                duelists,
                players,
                progressions,
                roomReads,
                matchmaking,
                blocks);
    }
}
