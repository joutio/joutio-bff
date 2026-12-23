package com.joutio.bff.screen.shared;

import com.joutio.identity.domain.query.UserAccount;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Le Premium du joueur connecté, présent seulement quand il est effectif.
 *
 * @param until son échéance, absente pour un droit sans échéance
 */
public record PremiumItem(@Nullable Instant until) {

    /** Le Premium du compte quand il est effectif (jugé à la résolution du joueur connecté), sinon {@code null}. */
    public static @Nullable PremiumItem of(boolean effective, UserAccount account) {
        if (!effective) {
            return null;
        }
        UserAccount.Premium premium = account.premium();
        if (premium == null) {
            return null;
        }
        return new PremiumItem(premium.premiumUntil());
    }
}
