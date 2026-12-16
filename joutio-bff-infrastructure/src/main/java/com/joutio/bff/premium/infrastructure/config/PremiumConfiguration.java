package com.joutio.bff.premium.infrastructure.config;

import com.joutio.bff.premium.application.service.PremiumService;
import com.joutio.bff.premium.domain.port.out.PremiumEntitlementPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte premium : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class PremiumConfiguration {

    @Bean
    public PremiumService premiumService(PremiumEntitlementPort entitlements) {
        return new PremiumService(entitlements);
    }
}
