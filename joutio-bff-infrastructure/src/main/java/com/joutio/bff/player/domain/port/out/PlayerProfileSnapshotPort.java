package com.joutio.bff.player.domain.port.out;

import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** L'état d'un profil de joueur, lu chez les propriétaires de ses données. */
@SecondaryPort
public interface PlayerProfileSnapshotPort {

    /** Ses lectures faites en parallèle. */
    CompletableFuture<PlayerProfileSnapshot> snapshot(PlayerIdentifier playerId);
}
