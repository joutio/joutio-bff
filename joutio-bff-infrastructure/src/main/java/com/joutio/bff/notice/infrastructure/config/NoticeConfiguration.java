package com.joutio.bff.notice.infrastructure.config;

import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.application.port.out.NoticeEventPort;
import com.joutio.bff.notice.application.service.ContentNoticeService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


/** Câblage du contexte notice : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class NoticeConfiguration {

    @Bean
    public ContentNoticeService contentNoticeService(ContentNotices notices, NoticeEventPort events) {
        return new ContentNoticeService(notices, events);
    }
}
