package com.joutio.bff.screen.shell;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** La coque, relue à l'ouverture de l'application et à son retour au premier plan. */
@RestController
public class ShellScreenController {

    private final ShellService shell;

    public ShellScreenController(ShellService shell) {
        this.shell = shell;
    }

    @GetMapping("/api/screens/shell")
    public CompletableFuture<ShellScreen> shell(SessionPlayer player) {
        return shell.screen(player.userId());
    }
}
