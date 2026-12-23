package com.joutio.bff.report.infrastructure.config;

import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.application.service.ReporterService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte report : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class ReportConfiguration {

    @Bean
    public ReporterService reporterService(ReporterPort reporters) {
        return new ReporterService(reporters);
    }
}
