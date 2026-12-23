package com.joutio.bff.screen.shared;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.query.UserAccount;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Le Premium montré au joueur connecté : présent seulement quand il est effectif, avec son échéance. */
class PremiumItemTest {

    private static final Instant UNTIL = Instant.parse("2027-01-31T00:00:00Z");

    @Test
    void an_effective_premium_shows_its_end() {
        assertThat(PremiumItem.of(true, account(premium(UNTIL)))).isEqualTo(new PremiumItem(UNTIL));
    }

    @Test
    void an_effective_premium_without_end_shows_no_end() {
        assertThat(PremiumItem.of(true, account(premium(null)))).isEqualTo(new PremiumItem(null));
    }

    @Test
    void a_premium_that_is_not_effective_or_absent_shows_nothing() {
        assertThat(PremiumItem.of(false, account(premium(UNTIL)))).isNull();
        assertThat(PremiumItem.of(true, account(null))).isNull();
    }

    private static UserAccount.Premium premium(@Nullable Instant until) {
        return new UserAccount.Premium(new UserPremiumIdentifier("premium-1"), PremiumSource.MANUAL, until,
                Instant.EPOCH);
    }

    private static UserAccount account(UserAccount.@Nullable Premium premium) {
        return new UserAccount(new UserIdentifier("me"), new EmailAddress("me@joutio.dev"), Set.of(), Instant.EPOCH,
                AccountStatus.ACTIVE, null, premium, null, null, null, 0);
    }
}
