package com.joutio.bff.screen.challenges;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'écran Défis, relu à son ouverture et au retour au premier plan, et la page suivante des défis reçus. */
@RestController
public class ChallengesScreenController {

    private final ChallengesService challenges;

    public ChallengesScreenController(ChallengesService challenges) {
        this.challenges = challenges;
    }

    @GetMapping("/api/screens/challenges")
    public CompletableFuture<ChallengesScreen> challenges(@Valid ChallengesScreenRequest request,
                                                          SessionPlayer player) {
        return challenges.screen(player.userId(), request);
    }
}
