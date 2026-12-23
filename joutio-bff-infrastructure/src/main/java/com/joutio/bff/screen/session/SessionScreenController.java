package com.joutio.bff.screen.session;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'entrée, relue au lancement, au retour au premier plan et aux signaux {@code ACCOUNT}, {@code SETTINGS}, {@code PROFILE}. */
@RestController
public class SessionScreenController {

    private final SessionScreenService session;

    public SessionScreenController(SessionScreenService session) {
        this.session = session;
    }

    @GetMapping("/api/screens/session")
    public CompletableFuture<SessionScreen> session(SessionPlayer player) {
        return session.screen(player);
    }
}
