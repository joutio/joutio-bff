package com.joutio.bff.room.application.port.out;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Salles et tickets, tels que matchmaking les sert ; {@code null} hors projection. */
@SecondaryPort
public interface RoomReadPort {

    CompletableFuture<Room> room(RoomIdentifier roomId);

    CompletableFuture<Matchmaking> matchmaking(MatchmakingIdentifier ticketId);
}
