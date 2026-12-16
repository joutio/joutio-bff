package com.joutio.bff.account.application.service;

import com.joutio.bff.account.domain.port.in.FindActiveAccountUseCase;
import com.joutio.bff.account.domain.port.out.ActiveAccountPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/** Le compte des joueurs actifs, lu dans les comptes suivis ({@link ActiveAccountPort}). */
@Service
public class ActiveAccountService implements FindActiveAccountUseCase {

    private final ActiveAccountPort activeAccounts;

    public ActiveAccountService(ActiveAccountPort activeAccounts) {
        this.activeAccounts = activeAccounts;
    }

    @Override
    public CompletableFuture<UserAccount> current(UserIdentifier userId) {
        return activeAccounts.current(userId);
    }
}
