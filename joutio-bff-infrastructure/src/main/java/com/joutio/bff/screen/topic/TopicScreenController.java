package com.joutio.bff.screen.topic;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * La fiche d'un sujet, relue à l'ouverture et aux signaux {@code FOLLOWED_TOPICS}, {@code PROGRESSION}, {@code LOCKER},
 * {@code GAMES} et {@code GAME_REWARD}.
 */
@RestController
public class TopicScreenController {

    private final TopicService topics;

    public TopicScreenController(TopicService topics) {
        this.topics = topics;
    }

    @GetMapping("/api/screens/topics/{topicId}")
    public CompletableFuture<TopicScreen> topic(@PathVariable String topicId, SessionPlayer player) {
        return topics.screen(player.userId(), topicId);
    }
}
