package com.joutio.bff.player.application.port.in;

import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Porter un titre de maîtrise ({@code update-equipped-title}). */
@PrimaryPort
public interface EquipTitleUseCase {

    /** Un titre porté doit être débloqué ; sans titre, il est ôté sans rien lire. */
    CompletableFuture<UpdatePlayerEquippedTitleCommand> equip(EquipTitleCommand command);
}
