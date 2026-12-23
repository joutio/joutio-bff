package com.joutio.bff.screen.history;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Toutes les parties du joueur, relues à l'ouverture, à chaque filtre et aux signaux {@code GAMES} et {@code GAME_REWARD}. */
@RestController
public class HistoryScreenController {

    private final HistoryService history;

    public HistoryScreenController(HistoryService history) {
        this.history = history;
    }

    @GetMapping("/api/screens/history")
    public CompletableFuture<HistoryScreen> history(@Valid HistoryScreenRequest request, SessionPlayer player) {
        return history.screen(player.userId(), request);
    }
}
