package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.RoomService;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/rooms} : les salles non terminales du joueur connecté, lues à l'ouverture ; chacune se suit ensuite par
 * la requête {@code room}. Créations, réponses, relance et annulation sont au catalogue ; la présence passe par le canal
 * STOMP {@code /topic/rooms/{roomId}/presence} ({@code PresenceChannelListener}).
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping
    public CompletableFuture<ResponseEntity<List<Room>>> mine() {
        return roomService.rooms(SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }
}
