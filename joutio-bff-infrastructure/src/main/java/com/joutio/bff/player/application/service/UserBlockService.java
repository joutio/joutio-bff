package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.aggregate.PlayerProfileAggregate;
import com.joutio.bff.player.domain.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/** Garde de blocage entre joueurs : {@link PlayerProfileAggregate} juge sur les relations lues chez player. */
@Service
public class UserBlockService implements CheckPlayerBlockUseCase {

    private final PlayerProfileSnapshotPort profiles;

    public UserBlockService(PlayerProfileSnapshotPort profiles) {
        this.profiles = profiles;
    }

    @Override
    public CompletableFuture<Void> requireNotBlocked(PlayerIdentifier playerId, PlayerIdentifier otherId) {
        return profiles.snapshot(playerId).thenAccept(snapshot ->
                PlayerProfileAggregate.from(snapshot).requireNotBlockedWith(otherId));
    }
}
