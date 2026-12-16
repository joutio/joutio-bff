package com.joutio.bff.room.application.service;

import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** {@link CheckPlayerBlockUseCase} sans aucun blocage, pour les tests qui ne portent pas sur le blocage. */
public final class TestUserBlocks {

    private TestUserBlocks() {
    }

    public static CheckPlayerBlockUseCase none() {
        CheckPlayerBlockUseCase blocks = mock(CheckPlayerBlockUseCase.class);
        when(blocks.requireNotBlocked(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        return blocks;
    }
}
