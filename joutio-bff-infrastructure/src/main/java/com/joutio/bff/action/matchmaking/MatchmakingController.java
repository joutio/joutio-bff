package com.joutio.bff.action.matchmaking;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/matchmakings} — les actions d'une recherche d'adversaire, au nom du joueur connecté. Le BFF nomme la
 * recherche et matchmaking juge ; son refus est traduit par le SDK au statut de sa catégorie.
 */
@RestController
@RequestMapping("/api/matchmakings")
public class MatchmakingController {

    private final CommandGateway commands;

    public MatchmakingController(CommandGateway commands) {
        this.commands = commands;
    }

    /** Lance la recherche ; {@code Location} désigne l'écran de la recherche. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompletableFuture<ResponseEntity<MatchmakingStarted>> start(
            @Valid @RequestBody StartMatchmakingRequest request, SessionPlayer player) {
        MatchmakingIdentifier matchmakingId = new MatchmakingIdentifier(UUID.randomUUID().toString());
        return commands.send(request.toCommand(matchmakingId, player)).thenApply(_ -> ResponseEntity
                .created(URI.create("/api/screens/matchmakings/" + matchmakingId.value()))
                .body(MatchmakingStarted.of(matchmakingId)));
    }

    /** « Annuler la recherche » : le joueur seul annule la sienne. */
    @DeleteMapping("/{matchmakingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> cancel(@PathVariable String matchmakingId, SessionPlayer player) {
        return commands.send(new MatchmakingCommand.CancelMatchmakingCommand(
                        new MatchmakingIdentifier(matchmakingId),
                        new PlayerIdentifier(player.userId().value()),
                        MatchmakingCancelReason.PLAYER_CANCELLED))
                .thenAccept(_ -> {
                });
    }
}
