package com.joutio.bff.session.application.service;

import com.joutio.bff.session.domain.model.SessionCredentials;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.session.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.session.application.port.out.ActiveAccountPort;
import com.joutio.identity.domain.query.UserAccount;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.util.concurrent.CompletableFuture;

/**
 * Le joueur connecté : son jeton et son compte suivi ({@link ActiveAccountPort}, tenu à jour par identity), jugé à
 * l'instant de la résolution. Un compte illisible laisse passer le joueur (la disponibilité prime).
 */
@Service
public class SessionPlayerService implements ResolveSessionPlayerUseCase {

    private static final Logger logger = LoggerFactory.getLogger(SessionPlayerService.class);

    private final ActiveAccountPort accounts;
    private final Clock clock;

    public SessionPlayerService(ActiveAccountPort accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    public CompletableFuture<SessionPlayer> resolve(SessionCredentials credentials) {
        return accounts.current(credentials.userId()).handle((account, failure) -> {
            if (failure != null) {
                logger.warn("Account lookup failed for {} (fail-open): {}",
                        credentials.userId().value(),
                        failure.toString());
                return SessionPlayer.unverified(credentials);
            }
            return SessionPlayer.of(credentials, account, clock.instant());
        });
    }

    @Override
    public SessionPlayer current(SessionCredentials credentials) {
        CompletableFuture<UserAccount> account = accounts.current(credentials.userId());
        boolean received = account.isDone() && !account.isCompletedExceptionally();
        if (!received) {
            return SessionPlayer.unverified(credentials);
        }
        return SessionPlayer.of(credentials, account.getNow(null), clock.instant());
    }
}
