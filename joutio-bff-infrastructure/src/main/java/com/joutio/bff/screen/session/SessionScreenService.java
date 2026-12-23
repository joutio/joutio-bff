package com.joutio.bff.screen.session;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PremiumItem;
import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/** Lit l'entrée : le profil et les réglages chez player, le compte chez identity, en parallèle. */
@Service
public class SessionScreenService {

    private final AccountReads accounts;
    private final PlayerReads players;

    public SessionScreenService(AccountReads accounts, PlayerReads players) {
        this.accounts = accounts;
        this.players = players;
    }

    public CompletableFuture<SessionScreen> screen(SessionPlayer player) {
        CompletableFuture<PlayerProfile> profile = players.profile(player.userId());
        CompletableFuture<PlayerSettings> settings = players.settings(player.userId());
        CompletableFuture<UserAccount> account = accounts.account(player.userId());
        return CompletableFuture.allOf(profile, settings, account).thenApply(_ -> new SessionScreen(
                profile.join() == null ? null : PlayerCard.of(profile.join()),
                settings.join().language(),
                PremiumItem.of(player.premium(), account.join())));
    }
}
