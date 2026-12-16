package com.joutio.bff.player.infrastructure.out.profile;

import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import com.joutio.bff.player.domain.port.out.ProgressionPort;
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
 * Compose l'état d'un profil, lu en parallèle chez ses propriétaires : récompenses et titres débloqués (progression), relations de blocage (player). Une progression absente ne débloque
 * rien.
 */
@Component
@SecondaryAdapter
public class PlayerProfileSnapshotAdapter implements PlayerProfileSnapshotPort {

    private final ProgressionPort progressions;
    private final PlayerProfilePort players;

    public PlayerProfileSnapshotAdapter(ProgressionPort progressions, PlayerProfilePort players) {
        this.progressions = progressions;
        this.players = players;
    }

    @Override
    public CompletableFuture<PlayerProfileSnapshot> snapshot(PlayerIdentifier playerId) {
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<@Nullable PlayerRewards> rewards = progressions.rewards(progressionPlayer);
        CompletableFuture<@Nullable PlayerUnlocks> unlocks = progressions.unlocks(progressionPlayer);
        CompletableFuture<List<PlayerIdentifier>> blocked = players.blockRelations(playerId);
        return CompletableFuture.allOf(rewards, unlocks, blocked).thenApply(_ ->
                new PlayerProfileSnapshot(
                        playerId,
                        micahRewarded(rewards.join()),
                        titlesOf(unlocks.join()),
                        new HashSet<>(blocked.join())));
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
