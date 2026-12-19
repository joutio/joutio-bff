package com.joutio.bff.player.domain.command;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Les commandes de personnalisation du profil du joueur connecté (son Premium compris), à l'instant où il les
 * demande ; la personnalisation les juge et rédige la commande de player.
 */
public sealed interface ProfileCustomizationCommand {

    SessionPlayer player();

    Instant at();

    /** Le joueur, tel que player le nomme. */
    default PlayerIdentifier playerId() {
        return player().playerId();
    }

    /** Changer l'avatar ({@code update-avatar}) ; sans options, l'effacer. */
    @Command
    record UpdateAvatarCommand(SessionPlayer player,
                               @Nullable AvatarOptions avatarOptions,
                               Instant at) implements ProfileCustomizationCommand {
    }

    /** Porter un titre ({@code update-equipped-title}) ; sans clé, ôter le titre porté. */
    @Command
    record EquipTitleCommand(SessionPlayer player,
                             @Nullable TitleKey title,
                             Instant at) implements ProfileCustomizationCommand {
    }
}
