package com.joutio.bff.player.application.port.in;

import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Changer l'avatar du joueur ({@code update-avatar}). */
@PrimaryPort
public interface UpdateAvatarUseCase {

    /** Un style réservé exige le Premium ou la récompense ; sans options, l'avatar est effacé sans rien lire. */
    CompletableFuture<UpdatePlayerAvatarCommand> update(UpdateAvatarCommand command);
}
