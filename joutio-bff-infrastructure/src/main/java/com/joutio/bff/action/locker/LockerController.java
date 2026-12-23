package com.joutio.bff.action.locker;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerLockerCommand;
import com.joutio.player.domain.command.PlayerLockerCommand.TakeOffAvatarCommand;
import com.joutio.player.domain.command.PlayerLockerCommand.TakeOffTitleCommand;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me/locker} — ce que porte le joueur connecté. Le BFF ne juge rien : le casier de player refuse un style
 * verrouillé ({@code micahLocked}, {@code premiumRequired}) ou un titre pas encore atteint ({@code titleNotEarned}).
 */
@RestController
@RequestMapping("/api/me/locker")
public class LockerController {

    private final CommandGateway commands;

    public LockerController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> wearAvatar(@Valid @RequestBody WearAvatarRequest request, SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    /** Ôte l'avatar : les initiales. */
    @DeleteMapping("/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> takeOffAvatar(SessionPlayer player) {
        return send(TakeOffAvatarCommand.of(player.playerId()));
    }

    @PutMapping("/title")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> wearTitle(@Valid @RequestBody WearTitleRequest request, SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @DeleteMapping("/title")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> takeOffTitle(SessionPlayer player) {
        return send(TakeOffTitleCommand.of(player.playerId()));
    }

    private CompletableFuture<Void> send(PlayerLockerCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
