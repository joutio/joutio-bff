package com.joutio.bff.telemetry.infrastructure.config;

import com.joutio.bff.telemetry.application.service.TelemetryService;
import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte telemetry : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class TelemetryConfiguration {

    @Bean
    public TelemetryService telemetryService(TelemetryRecorderPort recorder) {
        return new TelemetryService(recorder);
    }
}
