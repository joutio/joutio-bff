package com.joutio.bff.account;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.account.domain.model.SessionStanding;
import com.joutio.bff.account.infrastructure.in.security.SessionPlayerArgumentResolver;
import com.joutio.identity.domain.identifier.UserIdentifier;

import java.time.Clock;

/** Joueurs connectés des tests : actifs, sans suspension. */
public final class TestSessions {

    private TestSessions() {
    }

    /** Un joueur actif, sans rôle ni Premium. */
    public static SessionPlayer player(String userId) {
        return session(userId, false, false);
    }

    /** Un joueur actif Premium. */
    public static SessionPlayer premium(String userId) {
        return session(userId, false, true);
    }

    /** Un administrateur actif, sans Premium. */
    public static SessionPlayer admin(String userId) {
        return session(userId, true, false);
    }

    public static SessionPlayer session(String userId, boolean admin, boolean premium) {
        return new SessionPlayer(new UserIdentifier(userId), admin, SessionStanding.ACTIVE, null, premium);
    }

    /** Les joueurs connectés des tests : celui du jeton posé, actif, sans Premium. */
    public static ReadCurrentSessionPlayerUseCase players() {
        return query -> session(query.credentials().userId().value(), query.credentials().admin(), false);
    }

    /** Le joueur connecté d'un contrôleur de test monté seul ({@link #players()}). */
    public static SessionPlayerArgumentResolver resolver() {
        return new SessionPlayerArgumentResolver(players(), Clock.systemUTC());
    }
}
