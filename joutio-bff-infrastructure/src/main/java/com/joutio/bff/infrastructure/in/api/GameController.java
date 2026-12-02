package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.GameService;
import com.joutio.bff.infrastructure.in.api.response.EventEnvelopeResponse;
import com.joutio.bff.infrastructure.out.messaging.mapper.GameEventResponseMapper;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.http.ResponseEntity;
import com.joutio.game.domain.model.GameResultResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/games} — arène : réponse, abandon, historique des événements. La création d'une
 * partie passe par la salle ({@code POST /api/rooms} ou {@code POST /api/rooms/bot}).
 */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    /** Résultat de la partie vu par le lecteur, en ids ; la récompense est la ressource {@code game-reward}. */
    @GetMapping("/{gameId}/result")
    public CompletableFuture<ResponseEntity<GameResultResponse>> result(@PathVariable String gameId) {
        return gameService
                .result(gameId, SecurityHelper.getUserId())
                .thenApply(ResponseEntity::ok);
    }

    /**
     * Historique des événements d'une partie (même contrat que le push WebSocket) : le client
     * bootstrap son read model puis déduplique par {@code sequenceNumber}. Le service game mappe
     * son event store en {@code EventEnvelope} typés ; le BFF produit le contrat web
     * ({@link EventEnvelopeResponse}).
     */
    @GetMapping("/{gameId}/events")
    public CompletableFuture<ResponseEntity<List<EventEnvelopeResponse>>> events(
            @PathVariable String gameId) {
        return gameService
                .events(gameId, SecurityHelper.getUserId())
                .thenApply(envelopes -> envelopes.stream()
                        .map(GameEventResponseMapper::toEnvelope)
                        .flatMap(Optional::stream)
                        .toList())
                .thenApply(ResponseEntity::ok);
    }
}
