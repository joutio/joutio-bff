package com.joutio.bff.action.game;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.model.Rules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/games} — les actions d'un duel, au nom du joueur connecté. Game juge (partie en cours, manche courante,
 * échéance) et date la réception ; son refus est traduit par le SDK au statut de sa catégorie.
 */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final CommandGateway commands;

    public GameController(CommandGateway commands) {
        this.commands = commands;
    }

    /**
     * La réponse du joueur à la manche {@code round} (1 à 7). Idempotente : un renvoi après une coupure est sans effet,
     * et la manche dans le chemin l'empêche de tomber sur la suivante.
     */
    @PutMapping("/{gameId}/rounds/{round}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> answer(@PathVariable String gameId,
                                          @PathVariable @Min(1) @Max(Rules.TOTAL_ROUNDS) int round,
                                          @Valid @RequestBody AnswerQuestionRequest request,
                                          SessionPlayer player) {
        return send(request.toCommand(new GameIdentifier(gameId), RoundIdentifier.ofNumber(round), playerOf(player)));
    }

    /** Abandon : la partie est perdue par forfait, l'adversaire gagne. */
    @PutMapping("/{gameId}/forfeit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> forfeit(@PathVariable String gameId, SessionPlayer player) {
        return send(new GameCommand.ForfeitGameCommand(new GameIdentifier(gameId), playerOf(player)));
    }

    private CompletableFuture<Void> send(GameCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** Le joueur connecté, tel que game le nomme. */
    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
