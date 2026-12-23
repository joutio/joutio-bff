package com.joutio.bff.screen.search;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** La recherche globale, relue à chaque saisie ; aucun signal du fil. */
@RestController
public class SearchScreenController {

    private final SearchService search;

    public SearchScreenController(SearchService search) {
        this.search = search;
    }

    @GetMapping("/api/screens/search")
    public CompletableFuture<SearchScreen> search(@Valid SearchScreenRequest request, SessionPlayer player) {
        return search.screen(player.userId(), request);
    }
}
