package com.joutio.bff.action.game;

import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.model.Choice;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PUT /api/games/{gameId}/rounds/{round}/answer}.
 *
 * @param clientElapsedMs temps de réflexion mesuré par le client depuis l'affichage des réponses, borné par game avec
 *                        l'heure de réception ; absent, le temps serveur fait foi
 */
public record AnswerQuestionRequest(@NotNull Choice choice, @Nullable @Min(0) Long clientElapsedMs) {

    /** La réponse du joueur connecté à la manche {@code round} de la partie. */
    public GameCommand.AnswerQuestionCommand toCommand(GameIdentifier gameId, RoundIdentifier round,
                                                       PlayerIdentifier playerId) {
        return new GameCommand.AnswerQuestionCommand(gameId, playerId, round, choice, clientElapsedMs);
    }
}
