package com.joutio.bff.screen.titles;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Tous les titres du joueur, relus à l'ouverture, à chaque filtre et aux signaux {@code LOCKER} et {@code PROGRESSION}. */
@RestController
public class TitlesScreenController {

    private final TitlesService titles;

    public TitlesScreenController(TitlesService titles) {
        this.titles = titles;
    }

    @GetMapping("/api/screens/titles")
    public CompletableFuture<TitlesScreen> titles(@Valid TitlesScreenRequest request, SessionPlayer player) {
        return titles.screen(player.userId(), request);
    }
}
