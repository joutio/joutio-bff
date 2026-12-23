package com.joutio.bff.screen.topics;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'écran Sujets, relu à l'ouverture, à chaque saisie, filtre ou page, et au signal {@code FOLLOWED_TOPICS}. */
@RestController
public class TopicsScreenController {

    private final TopicsService topics;

    public TopicsScreenController(TopicsService topics) {
        this.topics = topics;
    }

    @GetMapping("/api/screens/topics")
    public CompletableFuture<TopicsScreen> topics(@Valid TopicsScreenRequest request, SessionPlayer player) {
        return topics.screen(player.userId(), request);
    }
}
