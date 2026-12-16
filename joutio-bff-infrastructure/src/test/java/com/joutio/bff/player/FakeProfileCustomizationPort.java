package com.joutio.bff.player;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.PlayerTitle;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Faux {@link ProfileCustomizationPort} : un joueur sans récompense ni titre, sauf réglage. */
public final class FakeProfileCustomizationPort implements ProfileCustomizationPort {

    public boolean micahRewarded;
    public final List<PlayerTitle> unlockedTitles = new ArrayList<>();
    public int reads;

    @Override
    public CompletableFuture<ProfileCustomization> customization(PlayerIdentifier playerId) {
        reads++;
        return CompletableFuture.completedFuture(ProfileCustomization.restore(
                playerId,
                micahRewarded,
                unlockedTitles));
    }
}
