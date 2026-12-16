package com.joutio.bff.room.infrastructure.out.session;

import com.joutio.bff.room.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.room.domain.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.domain.port.out.RoomPresencePort;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * La présence dans une salle que décident les sessions du joueur ({@link RoomPresencePort} du contexte session),
 * préparée et envoyée par le contexte room : entrée ({@link EnterRoomUseCase}), sortie ({@link LeaveRoomUseCase}).
 */
@Component
@SecondaryAdapter
public class RoomPresenceAdapter implements RoomPresencePort {

    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;

    public RoomPresenceAdapter(EnterRoomUseCase enterRoom, LeaveRoomUseCase leaveRoom) {
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
    }

    @Override
    public CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId) {
        return enterRoom.enter(roomId, roomPlayer(playerId));
    }

    @Override
    public CompletableFuture<Void> leave(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason) {
        return leaveRoom.leave(roomId, roomPlayer(playerId), reason);
    }

    /** Le joueur tel que matchmaking le nomme dans une salle. */
    private static com.joutio.matchmaking.domain.identifier.PlayerIdentifier roomPlayer(PlayerIdentifier playerId) {
        return new com.joutio.matchmaking.domain.identifier.PlayerIdentifier(playerId.value());
    }
}
