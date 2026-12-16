package com.joutio.bff.session.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.UserAccount;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** L'état du compte et le Premium effectif du joueur connecté, jugés à la résolution. */
class SessionPlayerTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final SessionCredentials CREDENTIALS = SessionCredentials.player(new UserIdentifier("u1"));

    @Test
    void an_active_account_is_allowed_with_its_premium() {
        UserAccount.Premium premium = premium(NOW.plusSeconds(86_400));

        SessionPlayer player = SessionPlayer.of(CREDENTIALS, account(AccountStatus.ACTIVE, null, premium), NOW);

        assertThat(player.standing()).isEqualTo(SessionStanding.ACTIVE);
        assertThat(player.allowed()).isTrue();
        assertThat(player.premium()).isTrue();
    }

    @Test
    void an_expired_premium_no_longer_counts() {
        UserAccount.Premium expired = premium(NOW.minusSeconds(1));

        SessionPlayer player = SessionPlayer.of(CREDENTIALS, account(AccountStatus.ACTIVE, null, expired), NOW);

        assertThat(player.premium()).isFalse();
    }

    @Test
    void a_suspended_account_is_refused_with_its_suspension() {
        UserAccount.Suspension suspension = suspension(NOW.plusSeconds(3_600));

        SessionPlayer player = SessionPlayer.of(CREDENTIALS, account(AccountStatus.SUSPENDED, suspension, null), NOW);

        assertThat(player.standing()).isEqualTo(SessionStanding.SUSPENDED);
        assertThat(player.allowed()).isFalse();
        assertThat(player.suspension()).isEqualTo(suspension);
    }

    @Test
    void an_ended_suspension_lets_the_player_in() {
        UserAccount.Suspension ended = suspension(NOW.minusSeconds(1));

        SessionPlayer player = SessionPlayer.of(CREDENTIALS, account(AccountStatus.SUSPENDED, ended, null), NOW);

        assertThat(player.standing()).isEqualTo(SessionStanding.ACTIVE);
        assertThat(player.suspension()).isNull();
    }

    @Test
    void an_unknown_or_deleted_account_is_refused() {
        SessionPlayer unknown = SessionPlayer.of(CREDENTIALS, null, NOW);
        SessionPlayer deleted = SessionPlayer.of(CREDENTIALS, account(AccountStatus.DELETED, null, null), NOW);

        assertThat(unknown.standing()).isEqualTo(SessionStanding.UNKNOWN);
        assertThat(deleted.standing()).isEqualTo(SessionStanding.UNKNOWN);
        assertThat(unknown.allowed()).isFalse();
    }

    @Test
    void an_unverified_player_passes_without_premium_and_keeps_the_role_of_the_token() {
        SessionCredentials admin = new SessionCredentials(new UserIdentifier("a1"), true);

        SessionPlayer player = SessionPlayer.unverified(admin);

        assertThat(player.allowed()).isTrue();
        assertThat(player.premium()).isFalse();
        assertThat(player.admin()).isTrue();
        assertThat(player.playerId().value()).isEqualTo("a1");
    }

    private static UserAccount.Premium premium(Instant until) {
        return new UserAccount.Premium(new UserPremiumIdentifier("p1"), PremiumSource.MANUAL, until, NOW.minusSeconds(60));
    }

    private static UserAccount.Suspension suspension(Instant until) {
        return new UserAccount.Suspension(
                new UserSuspensionIdentifier("s1"),
                UserSuspensionReason.SPAM,
                NOW.minusSeconds(60),
                until);
    }

    private static UserAccount account(AccountStatus status,
                                       UserAccount.@Nullable Suspension suspension,
                                       UserAccount.@Nullable Premium premium) {
        return new UserAccount(
                new UserIdentifier("u1"),
                new EmailAddress("u1@joutio.test"),
                Set.of(),
                NOW.minusSeconds(86_400),
                status,
                suspension,
                premium,
                null,
                null,
                null,
                1);
    }
}
