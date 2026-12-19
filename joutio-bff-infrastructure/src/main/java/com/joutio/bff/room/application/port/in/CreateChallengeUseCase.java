package com.joutio.bff.room.application.port.in;

import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Défier un joueur, ou lui proposer une revanche ({@code create-challenge}). */
@PrimaryPort
public interface CreateChallengeUseCase {

    /** Adversaire actif, sujet jouable, aucun blocage, revanche valide et garde de création respectée. */
    CompletableFuture<RoomCommand.CreateRoomCommand> challenge(CreateChallengeCommand command);
}
