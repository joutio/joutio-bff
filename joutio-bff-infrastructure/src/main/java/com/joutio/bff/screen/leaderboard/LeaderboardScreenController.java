package com.joutio.bff.screen.leaderboard;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Tous les classements d'un sujet, relus à l'ouverture, à chaque filtre ou page, et au signal {@code GAME_REWARD}. */
@RestController
public class LeaderboardScreenController {

    private final LeaderboardService leaderboards;

    public LeaderboardScreenController(LeaderboardService leaderboards) {
        this.leaderboards = leaderboards;
    }

    @GetMapping("/api/screens/topics/{topicId}/leaderboard")
    public CompletableFuture<LeaderboardScreen> leaderboard(@PathVariable String topicId,
                                                            @Valid LeaderboardScreenRequest request,
                                                            SessionPlayer player) {
        return leaderboards.screen(player.userId(), topicId, request);
    }
}
