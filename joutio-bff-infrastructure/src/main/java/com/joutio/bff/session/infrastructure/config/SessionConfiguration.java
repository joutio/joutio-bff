package com.joutio.bff.session.infrastructure.config;

import com.joutio.bff.session.application.port.out.HostLeasePort;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.application.service.SessionService;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte session : son service d'application, sans annotation Spring, et l'instance courante du BFF
 * ({@code <application>:<hostname>}), qui porte les sessions qu'elle ouvre.
 */
@Configuration
public class SessionConfiguration {

    @Bean
    public HostIdentifier localHost(@Value("${spring.application.name:joutio-bff}") String applicationName,
                                    @Value("${HOSTNAME:localhost}") String hostname) {
        return new HostIdentifier(applicationName + ":" + hostname);
    }

    @Bean
    public SessionService sessionService(Sessions sessions, HostLeasePort leases, SessionEventPort events) {
        return new SessionService(sessions, leases, events);
    }
}
