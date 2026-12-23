package com.joutio.bff.screen.duel;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.game.domain.identifier.GameIdentifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'arène d'un duel, lue à son ouverture et à la reprise d'une partie en cours. */
@RestController
public class DuelScreenController {

    private final DuelService duels;

    public DuelScreenController(DuelService duels) {
        this.duels = duels;
    }

    @GetMapping("/api/screens/games/{gameId}")
    public CompletableFuture<DuelScreen> duel(@PathVariable String gameId, SessionPlayer player) {
        return duels.screen(player.userId(), new GameIdentifier(gameId));
    }
}
