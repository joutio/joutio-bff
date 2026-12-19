package com.joutio.bff.shared.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** L'horloge du BFF, injectée partout où un instant est lu : les adaptateurs entrants qui datent les commandes. */
@Configuration
public class ClockConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
