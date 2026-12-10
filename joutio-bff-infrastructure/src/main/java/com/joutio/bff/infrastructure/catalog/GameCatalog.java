package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.game.domain.event.GameEvent;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.bff.application.command.Command;
import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.model.Choice;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

/** La partie en requête vivante et les commandes du duel. */
@Configuration(proxyBeanMethods = false)
public class GameCatalog {

    /**
     * Réponse à la manche {@code round} (1 à 7) : la manche rend le renvoi sûr, une réponse rejouée après une coupure ne
     * tombe pas sur la manche suivante. {@code clientElapsedMs}, temps de réflexion mesuré par le client depuis
     * l'affichage des réponses, est borné par game avec l'heure de réception ; absent, le temps serveur fait foi.
     */
    public record AnswerRequest(@NotBlank String gameId, @NotNull @Min(1) @Max(7) Integer round,
                                @NotNull Choice choice, @Nullable @Min(0) Long clientElapsedMs) {
    }

    /** Corps des commandes d'une partie. */
    public record GameRequest(@NotBlank String gameId) {
    }

    /**
     * La partie, puis chacun de ses {@code GameEvent} en {@code EventEnvelope} versionné par sa séquence. Tout joueur
     * connecté peut la suivre (spectateur compris).
     */
    @Bean
    Query<Game, GameEvent> game() {
        return Query.events("game", key -> new GameQuery.GetGameQuery(new GameIdentifier(key)), Game.class, Game::version, GameEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Horodatée à réception ; une réponse après l'échéance et sa grâce est refusée par game. */
    @Bean
    Command<AnswerRequest> answerQuestion() {
        return Command.of("answer-question", AnswerRequest.class,
                (user, body) -> new GameCommand.AnswerQuestionCommand(
                        new GameIdentifier(body.gameId()),
                        new PlayerIdentifier(user),
                        RoundIdentifier.values()[body.round() - 1],
                        body.choice(),
                        Instant.now(),
                        body.clientElapsedMs()));
    }

    /** Abandon : la partie est perdue par forfait. */
    @Bean
    Command<GameRequest> abandonGame() {
        return Command.of("abandon-game", GameRequest.class,
                (user, body) -> new GameCommand.ForfeitGameCommand(
                        new GameIdentifier(body.gameId()),
                        new PlayerIdentifier(user)));
    }
}
