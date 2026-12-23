package com.joutio.bff.screen.room;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'écran d'un salon, lu à son ouverture et au retour au premier plan. */
@RestController
public class RoomScreenController {

    private final RoomService rooms;

    public RoomScreenController(RoomService rooms) {
        this.rooms = rooms;
    }

    @GetMapping("/api/screens/rooms/{roomId}")
    public CompletableFuture<RoomScreen> room(@PathVariable String roomId, SessionPlayer player) {
        return rooms.screen(player.userId(), new RoomIdentifier(roomId));
    }
}
