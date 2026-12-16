package com.joutio.bff.session.infrastructure.config;

import com.joutio.bff.session.application.service.SessionPlayerService;
import com.joutio.bff.session.application.service.SessionService;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.domain.port.out.ActiveAccountPort;
import com.joutio.bff.session.domain.port.out.PlayerPresencePort;
import com.joutio.bff.session.domain.port.out.PlayerSessionsRepositoryPort;
import com.joutio.bff.session.domain.port.out.RoomPresencePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Câblage du contexte session : ses services d'application, sans annotation Spring, déclarés en beans pour cette
 * instance (application et pod).
 */
@Configuration
public class SessionConfiguration {

    @Bean
    public SessionService sessionService(
            PlayerSessionsRepositoryPort store,
            PlayerPresencePort players,
            RoomPresencePort rooms,
            @Value("${spring.application.name:joutio-bff}") String applicationName,
            @Value("${HOSTNAME:localhost}") String hostname) {
        return new SessionService(
                store,
                players,
                rooms,
                SessionInstance.of(applicationName, hostname),
                Clock.systemUTC());
    }

    @Bean
    public SessionPlayerService sessionPlayerService(ActiveAccountPort accounts) {
        return new SessionPlayerService(accounts, Clock.systemUTC());
    }
}
