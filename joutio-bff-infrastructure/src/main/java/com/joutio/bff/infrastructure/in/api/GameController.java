package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.GameService;
import com.joutio.game.domain.model.Game;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/games} : les parties en cours du joueur connecté. Une partie se lit et se suit par la requête
 * {@code game} du catalogue ; elle se crée par la salle, se joue par les commandes {@code answer-question} et
 * {@code abandon-game}.
 */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    /** Parties en cours du joueur connecté (bannière « Rejoindre »), lues à l'ouverture. */
    @GetMapping("/active")
    public CompletableFuture<ResponseEntity<List<Game>>> active() {
        return gameService.activeGames(SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }
}
