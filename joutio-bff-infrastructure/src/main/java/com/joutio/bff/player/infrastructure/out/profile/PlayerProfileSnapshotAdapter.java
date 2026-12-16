package com.joutio.bff.player.infrastructure.out.profile;

import com.joutio.bff.account.domain.port.in.FindActiveAccountUseCase;
import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
import com.joutio.bff.player.domain.model.PremiumGrant;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import com.joutio.bff.player.domain.port.out.ProgressionPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.PlayerTitle;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Compose l'état d'un profil, lu en parallèle chez ses propriétaires : compte actif (Premium, par le contexte account),
 * récompenses et titres débloqués (progression), relations de blocage (player). Une progression absente ne débloque
 * rien.
 */
@Component
@SecondaryAdapter
public class PlayerProfileSnapshotAdapter implements PlayerProfileSnapshotPort {

    private final FindActiveAccountUseCase accounts;
    private final ProgressionPort progressions;
    private final PlayerProfilePort players;

    public PlayerProfileSnapshotAdapter(FindActiveAccountUseCase accounts,
                                        ProgressionPort progressions,
                                        PlayerProfilePort players) {
        this.accounts = accounts;
        this.progressions = progressions;
        this.players = players;
    }

    @Override
    public CompletableFuture<PlayerProfileSnapshot> snapshot(PlayerIdentifier playerId) {
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<@Nullable UserAccount> account = accounts.current(new UserIdentifier(playerId.value()));
        CompletableFuture<@Nullable PlayerRewards> rewards = progressions.rewards(progressionPlayer);
        CompletableFuture<@Nullable PlayerUnlocks> unlocks = progressions.unlocks(progressionPlayer);
        CompletableFuture<List<PlayerIdentifier>> blocked = players.blockRelations(playerId);
        return CompletableFuture.allOf(account, rewards, unlocks, blocked).thenApply(_ ->
                new PlayerProfileSnapshot(
                        playerId,
                        premiumOf(account.join()),
                        micahRewarded(rewards.join()),
                        titlesOf(unlocks.join()),
                        new HashSet<>(blocked.join())));
    }

    private static @Nullable PremiumGrant premiumOf(@Nullable UserAccount account) {
        if (account == null || account.premium() == null) {
            return null;
        }
        UserAccount.Premium premium = account.premium();
        return new PremiumGrant(premium.source(), premium.premiumUntil());
    }

    private static boolean micahRewarded(@Nullable PlayerRewards rewards) {
        if (rewards == null) {
            return false;
        }
        return rewards.rewards().stream().anyMatch(grant -> grant.code() == RewardCode.MICAH_AVATAR);
    }

    private static List<PlayerTitle> titlesOf(@Nullable PlayerUnlocks unlocks) {
        if (unlocks == null) {
            return List.of();
        }
        return unlocks.titles().stream()
                .map(unlock -> new PlayerTitle(unlock.topicId(), unlock.tier()))
                .toList();
    }
}
