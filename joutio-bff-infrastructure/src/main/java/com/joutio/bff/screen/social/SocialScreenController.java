package com.joutio.bff.screen.social;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Le Social du joueur, relu à l'ouverture, à chaque onglet et au signal {@code FOLLOWS}. */
@RestController
public class SocialScreenController {

    private final SocialService social;

    public SocialScreenController(SocialService social) {
        this.social = social;
    }

    @GetMapping("/api/screens/social")
    public CompletableFuture<SocialScreen> social(@Valid SocialScreenRequest request, SessionPlayer player) {
        return social.screen(player.userId(), request);
    }
}
