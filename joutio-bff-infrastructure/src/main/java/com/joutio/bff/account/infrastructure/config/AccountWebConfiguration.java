package com.joutio.bff.account.infrastructure.config;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.infrastructure.in.security.SessionPlayerArgumentResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;
import java.util.List;

/** Les contrôleurs reçoivent le joueur connecté en paramètre ({@link SessionPlayerArgumentResolver}). */
@Configuration
public class AccountWebConfiguration implements WebMvcConfigurer {

    private final ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers;
    private final Clock clock;

    public AccountWebConfiguration(ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers, Clock clock) {
        this.sessionPlayers = sessionPlayers;
        this.clock = clock;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new SessionPlayerArgumentResolver(sessionPlayers.getObject(), clock));
    }
}
