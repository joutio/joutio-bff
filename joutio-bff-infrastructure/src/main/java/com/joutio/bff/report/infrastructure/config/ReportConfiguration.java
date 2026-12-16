package com.joutio.bff.report.infrastructure.config;

import com.joutio.bff.report.application.service.QuestionReportService;
import com.joutio.bff.report.application.service.UserReportService;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.application.port.out.ThemeReadPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte report : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class ReportConfiguration {

    @Bean
    public QuestionReportService questionReportService(ReporterPort reporters, ThemeReadPort theme) {
        return new QuestionReportService(reporters, theme);
    }

    @Bean
    public UserReportService userReportService(ReporterPort reporters) {
        return new UserReportService(reporters);
    }
}
