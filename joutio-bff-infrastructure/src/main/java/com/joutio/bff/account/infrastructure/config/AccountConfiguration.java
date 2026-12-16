package com.joutio.bff.account.infrastructure.config;

import com.joutio.bff.account.application.service.AccountDeletionService;
import com.joutio.bff.account.application.service.SessionPlayerService;
import com.joutio.bff.account.application.port.out.ActiveAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAuthPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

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
    public SessionPlayerService sessionPlayerService(ActiveAccountPort accounts) {
        return new SessionPlayerService(accounts, Clock.systemUTC());
    }

}
