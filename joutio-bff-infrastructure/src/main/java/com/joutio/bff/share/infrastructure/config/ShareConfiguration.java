package com.joutio.bff.share.infrastructure.config;

import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.bff.share.application.service.SharePageService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte share : liens universels ({@code joutio.share.*}) et service d'application, sans annotation
 * Spring, déclaré en bean.
 */
@Configuration
@EnableConfigurationProperties(ShareProperties.class)
public class ShareConfiguration {

    @Bean
    public SharePageService sharePageService(ShareContentPort content, ShareProperties properties) {
        return new SharePageService(content, properties.shareDefaultImage());
    }
}
