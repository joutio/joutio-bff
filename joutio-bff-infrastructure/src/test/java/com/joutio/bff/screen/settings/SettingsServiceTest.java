package com.joutio.bff.screen.settings;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.exception.UserProblems.UserNotFoundProblem;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.notification.domain.model.DisabledCategories;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerPresenceStatus;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.bff.screen.shared.PlayerCard;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les Réglages : compte, réglages et préférences réunis ; la page des joueurs bloqués, en lignes. */
class SettingsServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("me");

    private final AccountReads accounts = mock(AccountReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final NotificationReads notifications = mock(NotificationReads.class);
    private final PlayerRows rows = mock(PlayerRows.class);
    private final SettingsService service = new SettingsService(accounts, players, notifications, rows);

    @Test
    void the_settings_gather_the_account_the_settings_and_the_notification_preferences() {
        when(accounts.account(ME)).thenReturn(completedFuture(new UserAccount(ME, new EmailAddress("me@joutio.dev"),
                Set.of(SocialProvider.GOOGLE), Instant.EPOCH, AccountStatus.ACTIVE, null, null,
                LocalDate.of(2000, 5, 17), null, null, 0)));
        when(players.settings(ME)).thenReturn(completedFuture(new PlayerSettings(PLAYER, Language.EN, false, 0)));
        when(notifications.preferences(ME)).thenReturn(completedFuture(new NotificationPreferences(
                new com.joutio.notification.domain.identifier.PlayerIdentifier("me"),
                new DisabledCategories(Set.of(NotificationCategory.ROOM)), 2)));

        SettingsScreen screen = service.screen(TestSessions.player("me")).join();

        assertThat(screen).isEqualTo(new SettingsScreen("me@joutio.dev", Set.of(SocialProvider.GOOGLE),
                LocalDate.of(2000, 5, 17), null, Language.EN, false,
                Set.of(NotificationCategory.ROOM)));
    }

    @Test
    void an_account_unknown_to_identity_is_not_found() {
        when(accounts.account(ME)).thenReturn(completedFuture(null));
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(PLAYER)));
        when(notifications.preferences(ME)).thenReturn(completedFuture(NotificationPreferences.initial(
                new com.joutio.notification.domain.identifier.PlayerIdentifier("me"))));

        assertThatThrownBy(() -> service.screen(TestSessions.player("me")).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(UserNotFoundProblem.class);
    }

    @Test
    void the_blocked_players_are_those_the_player_blocked_most_recent_first() {
        PlayerBlock block = new PlayerBlock(PLAYER, new PlayerIdentifier("eve"), true, Instant.EPOCH, 0);
        PlayerRowItem eve = new PlayerRowItem(PlayerCard.of(profile("eve", "Eve", false)),
                PlayerPresenceStatus.OFFLINE);
        when(players.blocks(any())).thenReturn(completedFuture(page(1, List.of(block))));
        when(rows.of(List.of("eve"))).thenReturn(completedFuture(List.of(eve)));

        BlockedPlayersScreen screen = service.blocked(TestSessions.player("me"),
                new BlockedPlayersScreenRequest(null, null)).join();

        assertThat(screen.players().content()).containsExactly(eve);
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(players).blocks(request.capture());
        assertThat(request.getValue().filters()).extracting(FilterRequest::property).containsExactly("blockerId");
        assertThat(request.getValue().sorts().getFirst().property()).isEqualTo("changedAt");
    }
}
