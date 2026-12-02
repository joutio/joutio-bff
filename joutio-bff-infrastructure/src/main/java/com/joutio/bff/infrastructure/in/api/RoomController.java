package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.RoomService;
import com.joutio.bff.infrastructure.in.api.response.EventEnvelopeResponse;
import com.joutio.bff.infrastructure.out.messaging.mapper.RoomEventResponseMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/rooms} — historique d'une salle, repli de l'écran à l'ouverture. Créations, réponses, relance et
 * annulation sont au catalogue ; la présence passe par le canal STOMP {@code /topic/rooms/{roomId}/presence}
 * ({@code PresenceChannelListener}).
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping("/{roomId}/events")
    public CompletableFuture<ResponseEntity<List<EventEnvelopeResponse>>> events(@PathVariable String roomId) {
        return roomService
                .events(roomId)
                .thenApply(envelopes -> envelopes.stream()
                        .map(RoomEventResponseMapper::toEnvelope)
                        .flatMap(Optional::stream)
                        .toList())
                .thenApply(ResponseEntity::ok);
    }
}
