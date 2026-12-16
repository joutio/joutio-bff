package com.joutio.bff.session.infrastructure.config;

import com.joutio.bff.session.application.port.out.ActiveAccountPort;
import com.joutio.bff.session.application.port.out.PlayerPresencePort;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.application.service.SessionPlayerService;
import com.joutio.bff.session.application.service.SessionService;
import com.joutio.bff.session.domain.model.SessionInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Câblage du contexte session : ses services d'application, sans annotation Spring, déclarés en beans pour ce pod
 * (application et hôte).
 */
@Configuration
public class SessionConfiguration {

    @Bean
    public SessionService sessionService(
            Sessions sessions,
            SessionEventPort events,
            PlayerPresencePort players,
            @Value("${spring.application.name:joutio-bff}") String applicationName,
            @Value("${HOSTNAME:localhost}") String hostname) {
        return new SessionService(
                sessions,
                events,
                players,
                SessionInstance.of(applicationName, hostname),
                Clock.systemUTC());
    }

    @Bean
    public SessionPlayerService sessionPlayerService(ActiveAccountPort accounts) {
        return new SessionPlayerService(accounts, Clock.systemUTC());
    }
}
