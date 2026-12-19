package com.joutio.bff.room.infrastructure.config;

import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.room.application.handler.event.SessionEventHandler;
import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.application.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.application.port.out.RoomReadPort;
import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.application.service.MatchmakingService;
import com.joutio.bff.room.application.service.RoomPreparationService;
import com.joutio.bff.room.application.service.RoomPresenceService;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/**
 * Câblage du contexte room : limites de duels ({@code joutio.duel.limits.*}, lues par l'état du duelliste), grâce
 * d'une salle encore inconnue ({@code joutio.room-presence.not-found-grace}, 5 s) et services d'application, sans
 * annotation Spring, déclarés en beans, comme son handler des événements de session.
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
    public RoomPreparationService roomPreparationService(DuelistPort duelists) {
        return new RoomPreparationService(duelists);
    }

    @Bean
    public SessionEventHandler roomSessionEventHandler(EnterRoomUseCase enterRoom,
                                                       LeaveRoomUseCase leaveRoom,
                                                       CancelMatchmakingUseCase cancelMatchmaking) {
        return new SessionEventHandler(enterRoom, leaveRoom, cancelMatchmaking);
    }

    @Bean
    public RoomPresenceService roomPresenceService(
            DuelistPort duelists,
            RoomEntrantPort entrants,
            RoomReadPort roomReads,
            MatchmakingCommandPort matchmaking,
            CheckPlayerBlockUseCase blocks,
            CheckChannelSubscriptionUseCase subscriptions,
            RoomRefusalPort refusals,
            @Value("${joutio.room-presence.not-found-grace:5s}") Duration notFoundGrace) {
        return new RoomPresenceService(
                duelists,
                entrants,
                roomReads,
                matchmaking,
                blocks,
                subscriptions,
                refusals,
                notFoundGrace,
                Clock.systemUTC());
    }
}
