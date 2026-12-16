package com.joutio.bff.session.infrastructure.config;

import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.SessionOwnershipPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.application.service.SessionMaintenanceService;
import com.joutio.bff.session.application.service.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte session : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class SessionConfiguration {

    @Bean
    public SessionService sessionService(Sessions sessions, SessionEventPort events) {
        return new SessionService(sessions, events);
    }

    @Bean
    public SessionMaintenanceService sessionMaintenanceService(Sessions sessions,
                                                               SessionOwnershipPort ownership,
                                                               SessionEventPort events) {
        return new SessionMaintenanceService(sessions, ownership, events);
    }
}
