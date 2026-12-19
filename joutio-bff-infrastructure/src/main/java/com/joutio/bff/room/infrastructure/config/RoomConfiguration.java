package com.joutio.bff.room.infrastructure.config;

import com.joutio.bff.room.application.handler.event.SessionEventHandler;
import com.joutio.bff.room.application.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.room.application.port.in.EnterRoomUseCase;
import com.joutio.bff.room.application.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.application.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.application.port.out.RoomReadPort;
import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.application.service.DuelistService;
import com.joutio.bff.room.application.service.RoomPresenceService;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
    public SessionEventHandler roomSessionEventHandler(EnterRoomUseCase enterRoom,
                                                       LeaveRoomUseCase leaveRoom,
                                                       CancelMatchmakingUseCase cancelMatchmaking) {
        return new SessionEventHandler(enterRoom, leaveRoom, cancelMatchmaking);
    }

    @Bean
    public DuelistService duelistService(DuelistPort duelists) {
        return new DuelistService(duelists);
    }

    @Bean
    public RoomPresenceService roomPresenceService(
            RoomEntrantPort entrants,
            RoomReadPort roomReads,
            MatchmakingCommandPort matchmaking,
            CheckChannelSubscriptionUseCase subscriptions,
            RoomRefusalPort refusals,
            @Value("${joutio.room-presence.not-found-grace:5s}") Duration notFoundGrace) {
        return new RoomPresenceService(entrants, roomReads, matchmaking, subscriptions, refusals, notFoundGrace);
    }
}
