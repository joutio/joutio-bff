package com.joutio.bff.player.application.port.out;

import com.joutio.bff.player.domain.model.BlockRelations;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Les blocages entre joueurs, tels que player les sert. */
@SecondaryPort
public interface PlayerBlockPort {

    /** Les joueurs en relation de blocage avec lui, dans un sens ou dans l'autre. */
    CompletableFuture<BlockRelations> blockRelations(PlayerIdentifier playerId);
}
