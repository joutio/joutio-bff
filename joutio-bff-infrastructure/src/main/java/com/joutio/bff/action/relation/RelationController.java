package com.joutio.bff.action.relation;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerBlockCommand;
import com.joutio.player.domain.command.PlayerBlockCommand.BlockPlayerCommand;
import com.joutio.player.domain.command.PlayerBlockCommand.UnblockPlayerCommand;
import com.joutio.player.domain.command.PlayerFollowCommand;
import com.joutio.player.domain.command.PlayerFollowCommand.FollowPlayerCommand;
import com.joutio.player.domain.command.PlayerFollowCommand.UnfollowPlayerCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me/following} et {@code /api/me/blocks} — les suivis et les blocages du joueur connecté, idempotents.
 * Le BFF ne juge rien : player refuse de se suivre ou se bloquer soi-même, et un suivi entre deux joueurs bloqués
 * ({@code urn:joutio:player:unavailable}).
 */
@RestController
@RequestMapping("/api/me")
public class RelationController {

    private final CommandGateway commands;

    public RelationController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/following/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> follow(@PathVariable String playerId, SessionPlayer player) {
        return send(FollowPlayerCommand.of(player.playerId(), new PlayerIdentifier(playerId)));
    }

    @DeleteMapping("/following/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unfollow(@PathVariable String playerId, SessionPlayer player) {
        return send(UnfollowPlayerCommand.of(player.playerId(), new PlayerIdentifier(playerId)));
    }

    /** Bloque un joueur : les suivis tombent dans les deux sens, les défis et salles partagés aussi. */
    @PutMapping("/blocks/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> block(@PathVariable String playerId, SessionPlayer player) {
        return send(BlockPlayerCommand.of(player.playerId(), new PlayerIdentifier(playerId)));
    }

    @DeleteMapping("/blocks/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unblock(@PathVariable String playerId, SessionPlayer player) {
        return send(UnblockPlayerCommand.of(player.playerId(), new PlayerIdentifier(playerId)));
    }

    private CompletableFuture<Void> send(PlayerFollowCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    private CompletableFuture<Void> send(PlayerBlockCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
