package com.joutio.bff.screen.settings;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerSettings;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lit les Réglages : le compte chez identity, les réglages chez player et les préférences chez notification, en
 * parallèle ; et la page des joueurs bloqués, puis leurs lignes.
 */
@Service
public class SettingsService {

    private final AccountReads accounts;
    private final PlayerReads players;
    private final NotificationReads notifications;
    private final PlayerRows rows;

    public SettingsService(AccountReads accounts, PlayerReads players, NotificationReads notifications,
                           PlayerRows rows) {
        this.accounts = accounts;
        this.players = players;
        this.notifications = notifications;
        this.rows = rows;
    }

    public CompletableFuture<SettingsScreen> screen(SessionPlayer player) {
        CompletableFuture<UserAccount> account = accounts.account(player.userId()).thenApply(found -> {
            if (found == null) {
                throw new UserProblems.UserNotFoundProblem(player.userId());
            }
            return found;
        });
        CompletableFuture<PlayerSettings> settings = players.settings(player.userId());
        CompletableFuture<NotificationPreferences> preferences = notifications.preferences(player.userId());
        return CompletableFuture.allOf(account, settings, preferences).thenApply(_ -> SettingsScreen.of(
                account.join(), player.premium(), settings.join(), preferences.join()));
    }

    public CompletableFuture<BlockedPlayersScreen> blocked(SessionPlayer player, BlockedPlayersScreenRequest request) {
        CompletableFuture<SearchResponse<PlayerBlock>> page = players.blocks(SearchRules.of(
                List.of(SearchRules.equalTo("blockerId", player.userId().value())),
                SearchRules.descending("changedAt"),
                ScreenPages.of(request.page(), request.size())));
        return page.thenCompose(blocks -> rows.of(blocks.content().stream()
                        .map(block -> block.blockedId().value())
                        .toList()))
                .thenApply(lines -> new BlockedPlayersScreen(ScreenPages.<PlayerRowItem>withContent(page.join(), lines)));
    }
}
