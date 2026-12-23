package com.joutio.bff.screen.result;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.game.domain.identifier.GameIdentifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'écran de fin d'un duel, lu à la fin de la partie et relu à chaque part de la récompense comptée. */
@RestController
public class ResultScreenController {

    private final ResultService results;

    public ResultScreenController(ResultService results) {
        this.results = results;
    }

    @GetMapping("/api/screens/games/{gameId}/result")
    public CompletableFuture<ResultScreen> result(@PathVariable String gameId, SessionPlayer player) {
        return results.screen(player.userId(), new GameIdentifier(gameId));
    }
}
