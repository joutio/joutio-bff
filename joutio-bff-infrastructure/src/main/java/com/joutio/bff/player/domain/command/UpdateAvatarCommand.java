package com.joutio.bff.player.domain.command;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Le joueur change son avatar ({@code update-avatar}) ; sans options, il l'efface. */
@Command
public record UpdateAvatarCommand(PlayerIdentifier playerId, @Nullable AvatarOptions avatarOptions) {
}
