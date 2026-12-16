package com.joutio.bff.player;

import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.PlayerTitle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Faux {@link PlayerProfileSnapshotPort} : un joueur sans récompense, titre ni blocage, sauf réglage. */
public final class FakePlayerProfileSnapshotPort implements PlayerProfileSnapshotPort {

    public boolean micahRewarded;
    public final List<PlayerTitle> unlockedTitles = new ArrayList<>();
    public final Set<PlayerIdentifier> blockRelations = new HashSet<>();
    public int reads;

    @Override
    public CompletableFuture<PlayerProfileSnapshot> snapshot(PlayerIdentifier playerId) {
        reads++;
        return CompletableFuture.completedFuture(new PlayerProfileSnapshot(
                playerId,
                micahRewarded,
                unlockedTitles,
                blockRelations));
    }
}
