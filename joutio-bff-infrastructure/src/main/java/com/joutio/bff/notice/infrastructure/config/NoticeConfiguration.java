package com.joutio.bff.notice.infrastructure.config;

import com.joutio.bff.notice.application.service.ContentNoticeService;
import com.joutio.bff.notice.domain.port.out.ContentNoticeRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Câblage du contexte notice : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class NoticeConfiguration {

    @Bean
    public ContentNoticeService contentNoticeService(ContentNoticeRepositoryPort repository) {
        return new ContentNoticeService(repository, Clock.systemUTC());
    }
}
