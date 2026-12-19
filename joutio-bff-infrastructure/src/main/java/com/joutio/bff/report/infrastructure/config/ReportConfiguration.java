package com.joutio.bff.report.infrastructure.config;

import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.application.port.out.ThemeReadPort;
import com.joutio.bff.report.application.service.QuestionReportService;
import com.joutio.bff.report.application.service.ReporterService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte report : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class ReportConfiguration {

    @Bean
    public QuestionReportService questionReportService(ThemeReadPort theme) {
        return new QuestionReportService(theme);
    }

    @Bean
    public ReporterService reporterService(ReporterPort reporters) {
        return new ReporterService(reporters);
    }
}
