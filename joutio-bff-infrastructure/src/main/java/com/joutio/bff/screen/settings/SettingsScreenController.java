package com.joutio.bff.screen.settings;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Les Réglages, relus à l'ouverture et aux signaux {@code ACCOUNT} et {@code SETTINGS} ; les bloqués au signal {@code BLOCKS}. */
@RestController
public class SettingsScreenController {

    private final SettingsService settings;

    public SettingsScreenController(SettingsService settings) {
        this.settings = settings;
    }

    @GetMapping("/api/screens/settings")
    public CompletableFuture<SettingsScreen> settings(SessionPlayer player) {
        return settings.screen(player);
    }

    @GetMapping("/api/screens/settings/blocked")
    public CompletableFuture<BlockedPlayersScreen> blocked(@Valid BlockedPlayersScreenRequest request,
                                                           SessionPlayer player) {
        return settings.blocked(player, request);
    }
}
