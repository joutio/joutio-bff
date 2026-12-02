package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.Matchmakings;
import com.joutio.bff.infrastructure.in.api.response.EventEnvelopeResponse;
import com.joutio.bff.infrastructure.out.messaging.mapper.MatchmakingEventResponseMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/matchmaking/tickets} — historique d'un ticket d'appariement public, repli de l'écran à l'ouverture. Entrée
 * et annulation sont au catalogue ({@code enter-matchmaking}, {@code cancel-matchmaking}).
 */
@RestController
@RequestMapping("/api/matchmaking/tickets")
public class MatchmakingController {

    private final Matchmakings matchmakings;

    public MatchmakingController(Matchmakings matchmakings) {
        this.matchmakings = matchmakings;
    }

    @GetMapping("/{ticketId}/events")
    public CompletableFuture<ResponseEntity<List<EventEnvelopeResponse>>> events(@PathVariable String ticketId) {
        return matchmakings
                .events(ticketId)
                .thenApply(envelopes -> envelopes.stream()
                        .map(MatchmakingEventResponseMapper::toEnvelope)
                        .flatMap(Optional::stream)
                        .toList())
                .thenApply(ResponseEntity::ok);
    }
}
