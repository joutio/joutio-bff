package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.application.port.in.EquipTitleUseCase;
import com.joutio.bff.player.application.port.in.UpdateAvatarUseCase;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * La personnalisation du profil : chaque commande ({@code update-avatar}, {@code update-equipped-title}) charge la
 * {@link ProfileCustomization} pour elle, la fait juger, et rend la commande de player qu'elle a rédigée.
 */
@Service
public class ProfileCustomizationService implements UpdateAvatarUseCase, EquipTitleUseCase {

    private final ProfileCustomizationPort customizations;

    public ProfileCustomizationService(ProfileCustomizationPort customizations) {
        this.customizations = customizations;
    }

    @Override
    public CompletableFuture<UpdatePlayerAvatarCommand> update(UpdateAvatarCommand command) {
        return customizations.customization(command).thenApply(customization -> customization.handle(command));
    }

    @Override
    public CompletableFuture<UpdatePlayerEquippedTitleCommand> equip(EquipTitleCommand command) {
        return customizations.customization(command).thenApply(customization -> customization.handle(command));
    }
}
