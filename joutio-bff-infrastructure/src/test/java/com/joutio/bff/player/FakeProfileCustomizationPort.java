package com.joutio.bff.player;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.progression.domain.model.PlayerTitle;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Faux {@link ProfileCustomizationPort} : un joueur sans récompense ni titre, sauf réglage, dont les options d'avatar
 * nomment {@link #avatarStyle} ; le Premium est celui du joueur de la commande.
 */
public final class FakeProfileCustomizationPort implements ProfileCustomizationPort {

    public boolean micahRewarded;
    public final List<PlayerTitle> unlockedTitles = new ArrayList<>();
    public Optional<AvatarStyle> avatarStyle = Optional.empty();

    @Override
    public CompletableFuture<ProfileCustomization> customization(ProfileCustomizationCommand command) {
        return CompletableFuture.completedFuture(ProfileCustomization.restore(
                command.playerId(),
                command.player().premium(),
                micahRewarded,
                unlockedTitles,
                avatarStyle));
    }
}
