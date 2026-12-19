package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.application.port.out.PlayerBlockPort;
import com.joutio.bff.player.domain.model.BlockRelations;
import com.joutio.bff.player.domain.model.CheckPlayerBlockQuery;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Garde de blocage entre joueurs, pour ce que player ne refuse pas lui-même (suivre un joueur, entrer dans son salon
 * partagé) : {@link BlockRelations} juge sur les relations lues chez player.
 */
@Service
public class PlayerBlockService implements CheckPlayerBlockUseCase {

    private final PlayerBlockPort blocks;

    public PlayerBlockService(PlayerBlockPort blocks) {
        this.blocks = blocks;
    }

    @Override
    public CompletableFuture<Void> requireNotBlocked(CheckPlayerBlockQuery query) {
        return blocks.blockRelations(query.playerId())
                .thenAccept(relations -> relations.requireNotBlockedWith(query.otherId()));
    }
}
