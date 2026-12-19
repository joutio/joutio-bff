package com.joutio.bff.account.application.service;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.account.application.port.out.ActiveAccountPort;
import com.joutio.bff.account.domain.model.ReadCurrentSessionPlayerQuery;
import com.joutio.bff.account.domain.model.ResolveSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;

/**
 * Le joueur connecté : son jeton et son compte suivi ({@link ActiveAccountPort}, tenu à jour par identity), jugé à
 * l'instant de la résolution. Un compte illisible laisse passer le joueur (la disponibilité prime).
 */
@Service
public class SessionPlayerService implements ResolveSessionPlayerUseCase, ReadCurrentSessionPlayerUseCase {

    private static final Logger logger = LoggerFactory.getLogger(SessionPlayerService.class);

    private final ActiveAccountPort accounts;

    public SessionPlayerService(ActiveAccountPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public CompletableFuture<SessionPlayer> resolve(ResolveSessionPlayerQuery query) {
        SessionCredentials credentials = query.credentials();
        return accounts.current(credentials.userId()).handle((account, failure) -> {
            if (failure != null) {
                logger.warn("Account lookup failed for {} (fail-open): {}",
                        credentials.userId().value(),
                        failure.toString());
                return SessionPlayer.unverified(credentials);
            }
            return SessionPlayer.of(credentials, account, query.at());
        });
    }

    @Override
    public SessionPlayer current(ReadCurrentSessionPlayerQuery query) {
        SessionCredentials credentials = query.credentials();
        CompletableFuture<UserAccount> account = accounts.current(credentials.userId());
        boolean received = account.isDone() && !account.isCompletedExceptionally();
        if (!received) {
            return SessionPlayer.unverified(credentials);
        }
        return SessionPlayer.of(credentials, account.getNow(null), query.at());
    }
}
