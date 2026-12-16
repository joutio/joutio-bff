package com.joutio.bff.account.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * Le joueur connecté, auteur d'une commande ou d'une lecture : son compte, son rôle {@code ROLE_ADMIN} (jeton), l'état
 * de son compte et son Premium effectif (compte suivi, jugé à la résolution). Le même en HTTP et en STOMP.
 *
 * @param suspension la suspension en cours d'un compte {@link SessionStanding#SUSPENDED}, sinon absente
 */
public record SessionPlayer(UserIdentifier userId,
                            boolean admin,
                            SessionStanding standing,
                            UserAccount.@Nullable Suspension suspension,
                            boolean premium) implements ValueObject {

    public SessionPlayer {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(standing, "standing");
    }

    /** Le joueur de ce jeton et de son compte ({@code null} : inconnu d'identity), jugé à cet instant. */
    public static SessionPlayer of(SessionCredentials credentials, @Nullable UserAccount account, Instant at) {
        if (account == null || account.status() == AccountStatus.DELETED) {
            return new SessionPlayer(credentials.userId(), credentials.admin(), SessionStanding.UNKNOWN, null, false);
        }
        UserAccount.Suspension suspension = account.suspension();
        Instant suspendedUntil = null;
        if (suspension != null) {
            suspendedUntil = suspension.suspendedUntil();
        }
        if (AccountStatusRules.isSuspended(account.status(), suspendedUntil, at)) {
            return new SessionPlayer(
                    credentials.userId(),
                    credentials.admin(),
                    SessionStanding.SUSPENDED,
                    suspension,
                    false);
        }
        return new SessionPlayer(
                credentials.userId(),
                credentials.admin(),
                SessionStanding.ACTIVE,
                null,
                premiumOf(account, suspendedUntil, at));
    }

    /** Le joueur dont le compte n'est pas encore reçu : il passe, sans Premium. */
    public static SessionPlayer unverified(SessionCredentials credentials) {
        return new SessionPlayer(credentials.userId(), credentials.admin(), SessionStanding.UNVERIFIED, null, false);
    }

    /** Le joueur tel que player le nomme. */
    public PlayerIdentifier playerId() {
        return new PlayerIdentifier(userId.value());
    }

    /** Un compte actif, ou pas encore vérifié, est servi ; un compte suspendu, inconnu ou supprimé, non. */
    public boolean allowed() {
        return standing == SessionStanding.ACTIVE || standing == SessionStanding.UNVERIFIED;
    }

    private static boolean premiumOf(UserAccount account, @Nullable Instant suspendedUntil, Instant at) {
        UserAccount.Premium premium = account.premium();
        PremiumSource source = null;
        Instant premiumUntil = null;
        if (premium != null) {
            source = premium.source();
            premiumUntil = premium.premiumUntil();
        }
        return PremiumRules.isEffective(account.status(), suspendedUntil, source, premiumUntil, at);
    }
}
