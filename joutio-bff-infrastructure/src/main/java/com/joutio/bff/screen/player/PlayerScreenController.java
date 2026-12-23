package com.joutio.bff.screen.player;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** La fiche d'un joueur, relue à l'ouverture et aux signaux {@code FOLLOWS}, {@code BLOCKS} et {@code GAMES}. */
@RestController
public class PlayerScreenController {

    private final PlayerService player;

    public PlayerScreenController(PlayerService player) {
        this.player = player;
    }

    @GetMapping("/api/screens/players/{playerId}")
    public CompletableFuture<PlayerScreen> player(@PathVariable String playerId, SessionPlayer reader) {
        return player.screen(reader.userId(), playerId);
    }
}
