package com.joutio.bff.action.challenge;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.AcceptChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.CancelChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.DeclineChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.RemindChallengeCommand;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/challenges} — les actions d'un défi nominatif ou d'une revanche, au nom du joueur connecté. Le BFF ne
 * juge rien : il nomme le défi lancé, et matchmaking refuse ce qui ne tient pas et nomme le salon d'une acceptation ; son refus
 * est traduit par le SDK au statut de sa catégorie (404, 409, 429).
 */
@RestController
@RequestMapping("/api/challenges")
public class ChallengeController {

    private final CommandGateway commands;

    public ChallengeController(CommandGateway commands) {
        this.commands = commands;
    }

    /** Lance un défi, ou une revanche depuis une partie terminée. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompletableFuture<ChallengeIssued> issue(@Valid @RequestBody IssueChallengeRequest request, SessionPlayer player) {
        ChallengeIdentifier challengeId = new ChallengeIdentifier(UUID.randomUUID().toString());
        return send(request.toCommand(challengeId, player)).thenApply(_ -> ChallengeIssued.of(challengeId));
    }

    /**
     * L'adversaire accepte : matchmaking nomme alors le salon des deux joueurs, qui apparaît ensuite dans l'écran Défis
     * (signal {@code ROOMS} du fil). Idempotente.
     */
    @PutMapping("/{challengeId}/acceptance")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> accept(@PathVariable String challengeId, SessionPlayer player) {
        return send(new AcceptChallengeCommand(challenge(challengeId), playerOf(player)));
    }

    /** L'adversaire refuse. Idempotente. */
    @PutMapping("/{challengeId}/refusal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> decline(@PathVariable String challengeId, SessionPlayer player) {
        return send(new DeclineChallengeCommand(challenge(challengeId), playerOf(player)));
    }

    /** Le lanceur renvoie son défi, au plus toutes les 10 min. */
    @PostMapping("/{challengeId}/reminders")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> remind(@PathVariable String challengeId, SessionPlayer player) {
        return send(new RemindChallengeCommand(challenge(challengeId), playerOf(player)));
    }

    /** Le lanceur retire son défi. */
    @DeleteMapping("/{challengeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> cancel(@PathVariable String challengeId, SessionPlayer player) {
        return send(new CancelChallengeCommand(
                challenge(challengeId), playerOf(player), ChallengeCancelReason.PLAYER_CANCELLED));
    }

    private CompletableFuture<Void> send(ChallengeCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    private static ChallengeIdentifier challenge(String challengeId) {
        return new ChallengeIdentifier(challengeId);
    }

    /** Le joueur connecté, tel que matchmaking le nomme. */
    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
