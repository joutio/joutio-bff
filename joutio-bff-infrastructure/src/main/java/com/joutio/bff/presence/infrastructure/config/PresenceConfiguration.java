package com.joutio.bff.presence.infrastructure.config;

import com.joutio.bff.presence.application.service.PresenceSessionService;
import com.joutio.bff.presence.domain.model.PresenceInstance;
import com.joutio.bff.presence.domain.port.out.PlayerPresencePort;
import com.joutio.bff.presence.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.bff.room.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.room.domain.port.in.LeaveRoomUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte presence : le service des sessions, sans annotation Spring, déclaré en bean pour cette
 * instance (application et pod).
 */
@Configuration
public class PresenceConfiguration {

    @Bean
    public PresenceSessionService presenceSessionService(
            PresenceSessionRepositoryPort store,
            PlayerPresencePort players,
            EnterRoomUseCase enterRoom,
            LeaveRoomUseCase leaveRoom,
            @Value("${spring.application.name:joutio-bff}") String applicationName,
            @Value("${HOSTNAME:localhost}") String hostname) {
        return new PresenceSessionService(
                store,
                players,
                enterRoom,
                leaveRoom,
                PresenceInstance.of(applicationName, hostname));
    }
}
