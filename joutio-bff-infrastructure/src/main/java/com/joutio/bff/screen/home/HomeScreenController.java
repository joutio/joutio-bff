package com.joutio.bff.screen.home;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'Accueil et son onglet Suivis, relus à leur ouverture et au retour au premier plan. */
@RestController
public class HomeScreenController {

    private final HomeService home;
    private final FollowedTopicsService followed;

    public HomeScreenController(HomeService home, FollowedTopicsService followed) {
        this.home = home;
        this.followed = followed;
    }

    @GetMapping("/api/screens/home")
    public CompletableFuture<HomeScreen> home(SessionPlayer player) {
        return home.screen(player.userId(), player.premium());
    }

    @GetMapping("/api/screens/home/followed")
    public CompletableFuture<FollowedTopicsScreen> followed(@Valid FollowedTopicsScreenRequest request,
                                                            SessionPlayer player) {
        return followed.screen(player.userId(), request);
    }
}
