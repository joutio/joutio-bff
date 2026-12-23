package com.joutio.bff.action.settings;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerSettingsCommand;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** {@code /api/me/settings} — les réglages privés du joueur connecté, un par ressource ; player les valide. */
@RestController
public class SettingsController {

    private final CommandGateway commands;

    public SettingsController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/api/me/settings/language")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> language(@Valid @RequestBody UpdatePlayerLanguageRequest request,
                                            SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @PutMapping("/api/me/settings/auto-train")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> autoTrain(@RequestBody UpdatePlayerAutoTrainRequest request, SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    private CompletableFuture<Void> send(PlayerSettingsCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
