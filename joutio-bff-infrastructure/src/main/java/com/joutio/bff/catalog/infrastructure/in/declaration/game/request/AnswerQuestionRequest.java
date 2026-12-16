package com.joutio.bff.catalog.infrastructure.in.declaration.game.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.model.Choice;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Réponse à la manche {@code round} (1 à 7) : la manche rend le renvoi sûr, une réponse rejouée après une coupure ne
 * tombe pas sur la manche suivante. {@code clientElapsedMs}, temps de réflexion mesuré par le client depuis
 * l'affichage des réponses, est borné par game avec l'heure de réception ; absent, le temps serveur fait foi.
 */
public record AnswerQuestionRequest(@NotBlank String gameId, @NotNull @Min(1) @Max(7) Integer round,
                                    @NotNull Choice choice, @Nullable @Min(0) Long clientElapsedMs) {

    /** La réponse, horodatée à réception. */
    public GameCommand.AnswerQuestionCommand toCommand(SessionPlayer player) {
        return new GameCommand.AnswerQuestionCommand(
                new GameIdentifier(gameId),
                new PlayerIdentifier(player.userId().value()),
                RoundIdentifier.values()[round - 1],
                choice,
                Instant.now(),
                clientElapsedMs);
    }
}
