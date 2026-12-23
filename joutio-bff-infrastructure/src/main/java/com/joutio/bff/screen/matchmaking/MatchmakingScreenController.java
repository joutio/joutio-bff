package com.joutio.bff.screen.matchmaking;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'écran d'une recherche d'adversaire, lu à son ouverture et quand l'adversaire est trouvé. */
@RestController
public class MatchmakingScreenController {

    private final MatchmakingService searches;

    public MatchmakingScreenController(MatchmakingService searches) {
        this.searches = searches;
    }

    @GetMapping("/api/screens/matchmakings/{matchmakingId}")
    public CompletableFuture<MatchmakingScreen> matchmaking(@PathVariable String matchmakingId, SessionPlayer player) {
        return searches.screen(player.userId(), new MatchmakingIdentifier(matchmakingId));
    }
}
