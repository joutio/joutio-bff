package com.joutio.bff.screen.profile;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * Mon profil, son édition et ses sujets joués, relus à l'ouverture et aux signaux {@code PROFILE}, {@code LOCKER},
 * {@code FOLLOWS}, {@code PROGRESSION}, {@code GAMES} et {@code GAME_REWARD}.
 */
@RestController
public class ProfileScreenController {

    private final ProfileService profile;

    public ProfileScreenController(ProfileService profile) {
        this.profile = profile;
    }

    @GetMapping("/api/screens/profile")
    public CompletableFuture<ProfileScreen> profile(SessionPlayer player) {
        return profile.screen(player.userId());
    }

    @GetMapping("/api/screens/profile/edit")
    public CompletableFuture<ProfileEditScreen> edit(SessionPlayer player) {
        return profile.edit(player.userId());
    }

    @GetMapping("/api/screens/profile/topics")
    public CompletableFuture<SearchResponse<PlayedTopicItem>> topics(@Valid PlayedTopicsScreenRequest request,
                                                                     SessionPlayer player) {
        return profile.playedTopics(player.userId(), request);
    }
}
