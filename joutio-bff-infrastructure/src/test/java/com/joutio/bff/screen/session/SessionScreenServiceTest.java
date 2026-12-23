package com.joutio.bff.screen.session;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.screen.shared.PremiumItem;
import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** L'entrée : le joueur, sa langue, l'embarquement à faire et son Premium effectif. */
class SessionScreenServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("me");

    private final AccountReads accounts = mock(AccountReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final SessionScreenService service = new SessionScreenService(accounts, players);

    @Test
    void a_player_enters_with_their_card_language_and_premium() {
        when(players.profile(ME)).thenReturn(completedFuture(profile("me", "Mel", true)));
        when(players.settings(ME)).thenReturn(completedFuture(
                new PlayerSettings(PLAYER, Language.EN, true, 3)));
        when(accounts.account(ME)).thenReturn(completedFuture(account(NOW)));

        SessionScreen screen = service.screen(TestSessions.premium("me")).join();

        assertThat(screen.player().pseudonym()).isEqualTo("Mel");
        assertThat(screen.language()).isEqualTo(Language.EN);
        assertThat(screen.premium()).isEqualTo(new PremiumItem(NOW));
    }

    @Test
    void a_new_player_without_profile_yet_enters_without_a_card() {
        when(players.profile(ME)).thenReturn(completedFuture(null));
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(PLAYER)));
        when(accounts.account(ME)).thenReturn(completedFuture(account(null)));

        SessionScreen screen = service.screen(TestSessions.player("me")).join();

        assertThat(screen.player()).isNull();
        assertThat(screen.premium()).isNull();
    }

    private static UserAccount account(@Nullable Instant premiumUntil) {
        UserAccount.Premium premium = premiumUntil == null ? null : new UserAccount.Premium(
                new UserPremiumIdentifier("premium-1"), PremiumSource.MANUAL, premiumUntil, Instant.EPOCH);
        return new UserAccount(ME, new EmailAddress("me@joutio.dev"), Set.of(), Instant.EPOCH, AccountStatus.ACTIVE,
                null, premium, null, null, null, 0);
    }
}
