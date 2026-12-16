package com.joutio.bff.player.domain.command;

import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Le joueur porte un titre ({@code update-equipped-title}) ; sans titre, il ôte le sien. */
@Command
public record EquipTitleCommand(PlayerIdentifier playerId, @Nullable TitleKey title) {
}
