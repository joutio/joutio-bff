package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.domain.command.EquipTitleCommand;
import com.joutio.bff.player.domain.command.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.application.port.in.EquipTitleUseCase;
import com.joutio.bff.player.application.port.in.UpdateAvatarUseCase;
import com.joutio.bff.player.application.port.out.AvatarStylePort;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Prépare les commandes du profil que player ne peut pas juger seul ({@code update-avatar},
 * {@code update-equipped-title}) : la personnalisation est lue chez progression, {@link ProfileCustomization} décide et
 * rédige la commande.
 */
@Service
public class ProfileEditService implements UpdateAvatarUseCase, EquipTitleUseCase {

    private final ProfileCustomizationPort customizations;
    private final AvatarStylePort avatarStyles;

    public ProfileEditService(ProfileCustomizationPort customizations, AvatarStylePort avatarStyles) {
        this.customizations = customizations;
        this.avatarStyles = avatarStyles;
    }

    @Override
    public CompletableFuture<UpdatePlayerAvatarCommand> update(UpdateAvatarCommand command) {
        AvatarOptions options = command.avatarOptions();
        Optional<AvatarStyle> style = Optional.ofNullable(options).flatMap(avatarStyles::styleOf);
        return customizations.customization(command.playerId()).thenApply(customization ->
                customization.changeAvatar(
                        options,
                        style,
                        command.player().premium(),
                        Instant.now()));
    }

    @Override
    public CompletableFuture<UpdatePlayerEquippedTitleCommand> equip(EquipTitleCommand command) {
        return customizations.customization(command.playerId()).thenApply(customization ->
                customization.equipTitle(command.title(), Instant.now()));
    }
}
