package com.joutio.bff.screen.streak;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** La Série du joueur, relue à l'ouverture, à chaque fenêtre et au signal {@code PROGRESSION}. */
@RestController
public class StreakScreenController {

    private final StreakService streak;

    public StreakScreenController(StreakService streak) {
        this.streak = streak;
    }

    @GetMapping("/api/screens/profile/streak")
    public CompletableFuture<StreakScreen> streak(@Valid StreakScreenRequest request, SessionPlayer player) {
        return streak.screen(player.userId(), request);
    }
}
