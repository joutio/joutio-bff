package com.joutio.bff.player.domain.command;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Le joueur connecté change son avatar ({@code update-avatar}) ; sans options, il l'efface. Son Premium compte. */
@Command
public record UpdateAvatarCommand(SessionPlayer player, @Nullable AvatarOptions avatarOptions) {

    /** Le joueur, tel que player le nomme. */
    public PlayerIdentifier playerId() {
        return player.playerId();
    }
}
