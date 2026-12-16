package com.joutio.bff.moderation.infrastructure.config;

import com.joutio.bff.moderation.application.service.AdminUserSearchService;
import com.joutio.bff.moderation.application.port.out.AdminUserPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte moderation : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class ModerationConfiguration {

    @Bean
    public AdminUserSearchService adminUserSearchService(AdminUserPort adminUsers) {
        return new AdminUserSearchService(adminUsers);
    }
}
