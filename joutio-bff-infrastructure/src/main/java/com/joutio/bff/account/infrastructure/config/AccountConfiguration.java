package com.joutio.bff.account.infrastructure.config;

import com.joutio.bff.account.application.service.AccountDeletionService;
import com.joutio.bff.account.application.service.ActiveAccountService;
import com.joutio.bff.account.domain.port.out.ActiveAccountPort;
import com.joutio.bff.account.domain.port.out.IdentityAccountPort;
import com.joutio.bff.account.domain.port.out.IdentityAuthPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte account : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class AccountConfiguration {

    @Bean
    public AccountDeletionService accountDeletionService(
            IdentityAuthPort identityAuth,
            IdentityAccountPort identityAccounts) {
        return new AccountDeletionService(identityAuth, identityAccounts);
    }

    @Bean
    public ActiveAccountService activeAccountService(ActiveAccountPort activeAccounts) {
        return new ActiveAccountService(activeAccounts);
    }
}
